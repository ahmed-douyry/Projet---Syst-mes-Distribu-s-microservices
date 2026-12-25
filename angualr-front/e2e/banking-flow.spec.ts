import { expect, test, type Page } from '@playwright/test';
import { mkdir } from 'node:fs/promises';

const users = {
  client1: { username: process.env.DEMO_CLIENT_1_USERNAME ?? 'CLIENT_1', password: process.env.DEMO_CLIENT_1_PASSWORD },
  client2: { username: process.env.DEMO_CLIENT_2_USERNAME ?? 'CLIENT_2', password: process.env.DEMO_CLIENT_2_PASSWORD },
  advisor: { username: process.env.DEMO_ADVISOR_USERNAME ?? 'CONSEILLER', password: process.env.DEMO_ADVISOR_PASSWORD },
  admin: { username: process.env.DEMO_ADMIN_USERNAME ?? 'ADMIN', password: process.env.DEMO_ADMIN_PASSWORD },
};

test('CLIENT, CONSEILLER and ADMIN complete the KYC to bank account journey', async ({ browser, request }) => {
  const screenshots = 'output/playwright';
  await mkdir(screenshots, { recursive: true });
  const apiBaseUrl = process.env.E2E_API_URL ?? 'http://localhost:9999';
  await expect.poll(async () => {
    try {
      return (await request.get(`${apiBaseUrl}/EBANK-SERVICE/actuator/health`, { timeout: 3_000 })).status();
    } catch {
      return 0;
    }
  }, { timeout: 90_000, intervals: [1_000, 2_000, 5_000] }).toBe(200);
  for (const [role, user] of Object.entries(users)) {
    expect(user.password, `Set DEMO_${role.toUpperCase()}_PASSWORD in the local environment`).toBeTruthy();
  }

  const client1Context = await browser.newContext();
  const client1 = await client1Context.newPage();
  const client1Auth: string[] = [];
  client1.on('response', response => {
    if (!response.ok() && ['4300', '9999'].includes(new URL(response.url()).port)) {
      console.log(`API ${response.request().method()} ${new URL(response.url()).pathname} -> ${response.status()}`);
    }
  });
  client1.on('request', request => {
    const authorization = request.headers().authorization;
    if (authorization?.startsWith('Bearer ')) client1Auth.push(authorization);
  });

  await signIn(client1, users.client1.username, users.client1.password!);
  await client1.getByRole('link', { name: 'Profil et demandes' }).click();
  await expect(client1.getByRole('heading', { name: 'Mon profil et mes comptes' })).toBeVisible();
  await client1.screenshot({ path: `${screenshots}/client-profile.png`, fullPage: true });
  await client1.getByLabel('Téléphone').fill('+212600000001');
  await client1.getByLabel('Date de naissance').fill('1998-04-12');
  await client1.getByLabel('Adresse').fill('Casablanca, Maroc');
  await client1.getByRole('button', { name: 'Enregistrer le profil' }).click();
  await expect(client1.getByText('Profil enregistré.')).toBeVisible();
  let kycNeedsApproval = false;
  const kycStatus = await client1.locator('.panel').nth(1).locator('p strong').innerText();
  if (kycStatus === 'NOT_STARTED' || kycStatus === 'REJECTED') {
    await client1.getByLabel('Numéro de pièce').fill('E2E-C1-2026');
    await client1.getByRole('button', { name: 'Soumettre le dossier KYC' }).click();
    await expect(client1.getByText('Dossier envoyé au conseiller.')).toBeVisible();
    kycNeedsApproval = true;
  } else {
    kycNeedsApproval = kycStatus === 'PENDING';
  }

  const advisorContext = await browser.newContext();
  const advisor = await advisorContext.newPage();
  advisor.on('dialog', dialog => dialog.accept());
  let advisorToken = '';
  let approvalUrl = '';
  advisor.on('request', request => {
    if (request.url().includes('/EBANK-SERVICE/account-requests/') && request.url().endsWith('/decision')) {
      advisorToken = request.headers().authorization ?? '';
      approvalUrl = request.url();
    }
  });
  await signIn(advisor, users.advisor.username, users.advisor.password!);
  await advisor.getByRole('link', { name: 'Dossiers et décisions' }).click();
  await expect(advisor.getByRole('heading', { name: /Dossiers KYC en attente/ })).toBeVisible();
  await advisor.screenshot({ path: `${screenshots}/advisor-dashboard.png`, fullPage: true });
  if (kycNeedsApproval) {
    await advisor.getByRole('button', { name: 'Valider', exact: true }).click();
    await expect(advisor.getByText('Aucun dossier KYC en attente.')).toBeVisible();
  }

  await client1.getByRole('link', { name: 'Comptes bancaires' }).click();
  await expect(client1.getByRole('heading', { name: /Vue d’ensemble/ })).toBeVisible();
  const accountCards = client1.getByRole('button', { name: /Voir le détail du compte/ });
  let adminContext: Awaited<ReturnType<typeof browser.newContext>> | undefined;
  let admin: Page | undefined;
  let openingLimitToRestore: string | undefined;
  if (await accountCards.count() > 0) {
    adminContext = await browser.newContext();
    admin = await adminContext.newPage();
    admin.on('dialog', dialog => dialog.accept());
    await signIn(admin, users.admin.username, users.admin.password!);
    await admin.getByRole('link', { name: 'Administration' }).click();
    const limitRow = admin.locator('.rules label').filter({ hasText: 'Nombre maximal de comptes par client' });
    const limitInput = limitRow.locator('input');
    const configuredLimit = await limitInput.inputValue();
    const requiredLimit = (await accountCards.count()) + 1;
    if (Number(configuredLimit) < requiredLimit) {
      openingLimitToRestore = configuredLimit;
      await limitInput.fill(String(requiredLimit));
      await limitRow.getByRole('button', { name: 'Enregistrer' }).click();
      await expect(admin.getByText('Paramètre métier enregistré.')).toBeVisible();
    }
  }
  if (await accountCards.count() === 0) {
    await client1.getByRole('link', { name: 'Profil et demandes' }).click();
    await submitOpeningRequest(client1, 'CURRENT_ACCOUNT', 'MAD');
    await expect(client1.getByText('PENDING', { exact: true })).toBeVisible();
    await advisor.getByRole('button', { name: 'Actualiser' }).first().click();
    await expect(advisor.getByText('Demandes en attente · 1')).toBeVisible();
    await advisor.getByRole('button', { name: 'Accepter', exact: true }).first().click();
    await expect(advisor.getByText('Demandes en attente · 0')).toBeVisible();
    await expect.poll(() => advisorToken).toContain('Bearer ');
    const duplicateDecision = await advisorContext.request.post(approvalUrl, {
      headers: { authorization: advisorToken }, data: { status: 'APPROVED', reason: '' },
    });
    expect(duplicateDecision.status()).toBe(409);
  }

  await client1.getByRole('link', { name: 'Notifications' }).click();
  await expect(client1.getByText('Votre compte de démonstration est disponible.').first()).toBeVisible({ timeout: 30_000 });
  await client1.getByRole('link', { name: 'Comptes bancaires' }).click();
  await expect(client1.getByRole('button', { name: /Voir le détail du compte/ }).first()).toBeVisible();
  await client1.getByRole('button', { name: /Voir le détail du compte/ }).first().click();
  await expect(client1.getByRole('heading', { name: 'Détail du compte' })).toBeVisible();
  await client1.screenshot({ path: `${screenshots}/client-account-detail.png`, fullPage: true });
  const accountId = (await client1.locator('.dialog-id').innerText()).trim();
  const [download] = await Promise.all([
    client1.waitForEvent('download'),
    client1.getByRole('button', { name: 'Télécharger le RIB fictif PDF' }).click(),
  ]);
  expect(download.suggestedFilename()).toBe('ebank-rib-fictif.pdf');
  await client1.getByRole('button', { name: 'Fermer', exact: true }).click();

  await client1.getByRole('link', { name: 'Profil et demandes' }).click();
  await submitOpeningRequest(client1, 'SAVING_ACCOUNT', 'MAD');
  await advisor.getByRole('button', { name: 'Actualiser' }).first().click();
  await expect(advisor.getByText('Demandes en attente · 1')).toBeVisible();
  await advisor.getByPlaceholder('Motif du refus').fill('Dossier de démonstration refusé');
  await advisor.getByRole('button', { name: 'Refuser', exact: true }).last().click();
  await expect(advisor.getByText('Demandes en attente · 0')).toBeVisible();
  await client1.goto('/profile');
  await expect(client1.getByRole('heading', { name: 'Mon profil et mes comptes' })).toBeVisible();
  await expect(client1.getByText('Dossier de démonstration refusé', { exact: true }).last()).toBeVisible();
  await submitOpeningRequest(client1, 'CURRENT_ACCOUNT', 'MAD');
  await client1.getByRole('button', { name: 'Annuler', exact: true }).last().click();
  await expect(client1.getByText('CANCELLED', { exact: true })).toBeVisible();

  const client2Context = await browser.newContext();
  const client2 = await client2Context.newPage();
  let client2Token = '';
  client2.on('request', request => {
    if (request.url().endsWith('/EBANK-SERVICE/bankAccounts/mine')) client2Token = request.headers().authorization ?? '';
  });
  await signIn(client2, users.client2.username, users.client2.password!);
  await expect.poll(() => client2Token).toContain('Bearer ');
  const forbiddenAccount = await client2Context.request.get(`${apiBaseUrl}/EBANK-SERVICE/bankAccounts/mine/${encodeURIComponent(accountId)}`, {
    headers: { authorization: client2Token },
  });
  expect(forbiddenAccount.status()).toBe(404);

  if (!adminContext) {
    adminContext = await browser.newContext();
    admin = await adminContext.newPage();
    admin.on('dialog', dialog => dialog.accept());
    await signIn(admin, users.admin.username, users.admin.password!);
    await admin.getByRole('link', { name: 'Administration' }).click();
  }
  if (!admin || !adminContext) throw new Error('Admin page was not initialized');
  await expect(admin.getByRole('heading', { name: 'Supervision eBank' })).toBeVisible();
  await expect(admin.getByRole('heading', { name: 'Journal d’audit récent' })).toBeVisible();
  await admin.screenshot({ path: `${screenshots}/admin-dashboard.png`, fullPage: true });
  const limitRow = admin.locator('.rules label').filter({ hasText: 'Nombre maximal de comptes par client' });
  const accountLimit = limitRow.locator('input');
  if (openingLimitToRestore !== undefined) {
    await accountLimit.fill(openingLimitToRestore);
    await limitRow.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(admin.getByText('Paramètre métier enregistré.')).toBeVisible();
  }
  const originalLimit = await accountLimit.inputValue();
  await accountLimit.fill(String(Number(originalLimit) + 1));
  await limitRow.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(admin.getByText('Paramètre métier enregistré.')).toBeVisible();
  await accountLimit.fill(originalLimit);
  await limitRow.getByRole('button', { name: 'Enregistrer' }).click();
  const firstAccountRow = admin.locator('table tbody tr').first();
  await firstAccountRow.locator('select').selectOption('SUSPENDED');
  await firstAccountRow.getByRole('button', { name: 'Appliquer' }).click();
  await firstAccountRow.locator('select').selectOption('ACTIVE');
  await firstAccountRow.getByRole('button', { name: 'Appliquer' }).click();
  await expect(admin.getByText('Statut du compte mis à jour.')).toBeVisible();

  await Promise.all([client1Context.close(), client2Context.close(), advisorContext.close(), adminContext.close()]);
});

async function signIn(page: Page, username: string, password: string): Promise<void> {
  await page.goto('/accounts');
  await page.locator('#username').waitFor({ state: 'visible', timeout: 30_000 });
  await page.locator('#username').fill(username);
  await page.locator('#password').fill(password);
  await page.locator('#kc-login').click();
  await expect(page.getByRole('heading', { name: /Vue d’ensemble/ })).toBeVisible({ timeout: 45_000 });
}

async function submitOpeningRequest(page: Page, type: 'CURRENT_ACCOUNT' | 'SAVING_ACCOUNT', currency: 'MAD' | 'EUR' | 'USD'): Promise<void> {
  const newRequest = page.getByRole('button', { name: 'Nouvelle demande' });
  if (await newRequest.isVisible().catch(() => false)) await newRequest.click();
  await page.locator('select[formControlName="type"]').selectOption(type);
  await page.getByRole('button', { name: 'Suivant', exact: true }).click();
  await page.getByRole('button', { name: 'Suivant', exact: true }).click();
  await page.getByRole('button', { name: 'Suivant', exact: true }).click();
  await page.locator('select[formControlName="currency"]').selectOption(currency);
  await page.getByRole('button', { name: 'Suivant', exact: true }).click();
  await page.locator('.terms-check input').check();
  await page.getByRole('button', { name: 'Demander l’ouverture' }).click();
}
