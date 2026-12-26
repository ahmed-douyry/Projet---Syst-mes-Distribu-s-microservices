import { Component, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';
import { AccountsApi, BankAccountAudit, BusinessRule, OutboxFailure } from '../services/accounts-api';
import { ProfileApi } from '../services/profile-api';
import { Account } from '../model/accounts.mode';

@Component({
  selector: 'app-admin', imports: [DatePipe, DecimalPipe],
  template: `
    <main class="admin-page">
      <header><p class="eyebrow">ADMINISTRATION</p><h1>Supervision eBank</h1><p>Comptes, règles métier et historique des opérations sensibles.</p></header>
      @if(error()){<p class="error" role="alert">{{error()}}</p>}
      @if(message()){<p class="success" role="status">{{message()}}</p>}
      @if(loading()){<p role="status">Chargement de la supervision…</p>} @else {
        <section class="stats" aria-label="Statistiques des comptes">
          <article><span>Comptes</span><b>{{accounts().length}}</b></article><article><span>Actifs</span><b>{{count('ACTIVE')}}</b></article><article><span>Suspendus ou bloqués</span><b>{{count('SUSPENDED')+count('BLOCKED')}}</b></article>
        </section>
        <section class="panel"><h2>Paramètres métier</h2><p>Les changements prennent effet pour les nouvelles demandes et validations.</p>
          @if(!rules().length){<p class="empty">Aucun paramètre disponible.</p>}
          <div class="rules">@for(rule of rules();track rule.key){<label>{{ruleLabel(rule.key)}}<span><input #value type="number" [min]="rule.key==='max-accounts-per-client'?1:0" [max]="rule.key==='max-accounts-per-client'?20:10000000" [step]="rule.key==='max-accounts-per-client'?1:'0.01'" [value]="rule.value"><button type="button" (click)="saveRule(rule,value.value)">Enregistrer</button></span></label>}</div>
        </section>
        <section class="panel"><div class="section-head"><h2>Comptes bancaires</h2><label class="search">Rechercher<input #search type="search" placeholder="Numéro, identifiant, type" (input)="query.set(search.value);page.set(1)"></label></div>
          @if(!filtered().length){<p class="empty">Aucun compte ne correspond à la recherche.</p>} @else {
            <div class="table"><table><thead><tr><th>Compte</th><th>Type</th><th>Solde</th><th>Statut</th><th>Action</th></tr></thead><tbody>@for(a of pageItems();track a.id){<tr><td>{{a.accountNumber||a.id}}</td><td>{{a.type}}</td><td>{{a.balance|number:'1.2-2'}} {{a.currency||'MAD'}}</td><td><span class="badge" [class.active]="a.status==='ACTIVE'">{{a.status||'—'}}</span></td><td><select #status [value]="a.status||'ACTIVE'" [attr.aria-label]="'Nouveau statut pour '+(a.accountNumber||a.id)"><option>ACTIVE</option><option>SUSPENDED</option><option>BLOCKED</option><option>CLOSED</option></select><button type="button" (click)="save(a,status.value)">Appliquer</button></td></tr>}</tbody></table></div>
            <nav class="pagination" aria-label="Pagination des comptes"><span>{{filtered().length}} compte(s) · page {{page()}} / {{pageCount()}}</span><button type="button" (click)="page.set(page()-1)" [disabled]="page()<=1">Précédent</button><button type="button" (click)="page.set(page()+1)" [disabled]="page()>=pageCount()">Suivant</button></nav>
          }
        </section>
        <section class="panel"><h2>Journal d’audit récent</h2>@if(!audit().length){<p class="empty">Aucune modification de compte enregistrée.</p>}@else {<div class="table"><table><thead><tr><th>Date</th><th>Compte</th><th>Acteur</th><th>Transition</th><th>Motif</th><th>Corrélation</th></tr></thead><tbody>@for(item of audit();track item.id){<tr><td>{{item.createdAt|date:'short'}}</td><td>{{item.accountId}}</td><td>{{item.actorSubject}}</td><td>{{item.oldStatus}} → {{item.newStatus}}</td><td>{{item.reason||'—'}}</td><td>{{item.correlationId}}</td></tr>}</tbody></table></div>}</section>
        <section class="panel"><h2>Événements non livrés</h2>@if(!failedEvents().length&&!failedKycEvents().length){<p class="empty">Aucun événement en échec définitif.</p>}@for(item of failedEvents();track item.id){<article class="failed-event"><div><strong>{{item.eventType}}</strong><small>{{item.aggregateId}} · {{item.attempts}} tentatives</small><p>{{item.lastError||'Erreur inconnue'}}</p></div><button type="button" (click)="retryEvent(item,false)">Relancer</button></article>}@for(item of failedKycEvents();track item.id){<article class="failed-event"><div><strong>{{item.eventType}} · KYC</strong><small>{{item.aggregateId}} · {{item.attempts}} tentatives</small><p>{{item.lastError||'Erreur inconnue'}}</p></div><button type="button" (click)="retryEvent(item,true)">Relancer</button></article>}</section>
      }
    </main>`,
  styles: [`:host{display:block}.admin-page{max-width:1240px;margin:auto;padding:28px;display:grid;gap:18px}.stats{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px}.stats article,.panel{padding:18px;border:1px solid var(--border,#dce5e8);border-radius:14px;background:var(--surface,#fff)}.stats span{display:block;color:var(--muted)}.stats b{font-size:24px}.section-head{display:flex;align-items:center;justify-content:space-between;gap:16px}.rules{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:10px}.rules label{display:grid;gap:7px}.rules label span{display:flex;gap:8px}.rules input,.search input,select{min-width:0;padding:9px;border:1px solid #aab8c0;border-radius:8px}.rules input{flex:1}.table{overflow:auto}table{width:100%;border-collapse:collapse}td,th{text-align:left;padding:12px;border-bottom:1px solid #e2e9eb;white-space:nowrap}.badge{border-radius:99px;background:#eef1f3;padding:4px 8px}.badge.active{color:#126d47;background:#e4f4eb}button{padding:8px 12px;border:0;border-radius:8px;background:#0b5e69;color:white;font-weight:600;cursor:pointer}.rules button{white-space:nowrap}.pagination{display:flex;justify-content:space-between;align-items:center;gap:12px;padding-top:12px}.empty{padding:18px;background:#f7f9fa;border-radius:10px}.error{color:#982d2d}.success{color:#126d47}@media(max-width:700px){.admin-page{padding:14px}.stats,.rules{grid-template-columns:1fr}.section-head{align-items:stretch;flex-direction:column}.pagination{flex-wrap:wrap}.panel{padding:14px}}`]
})
export class AdminPage {
  private api = inject(AccountsApi);private profiles=inject(ProfileApi);
  accounts = signal<Account[]>([]); rules = signal<BusinessRule[]>([]); audit = signal<BankAccountAudit[]>([]);failedEvents=signal<OutboxFailure[]>([]);failedKycEvents=signal<OutboxFailure[]>([]);
  query = signal(''); page = signal(1); loading = signal(true); error = signal(''); message = signal('');
  readonly pageSize = 15;
  filtered = () => this.accounts().filter(a => (a.id + ' ' + a.accountNumber + ' ' + a.type + ' ' + a.status).toLowerCase().includes(this.query().toLowerCase()));
  pageCount = () => Math.max(1, Math.ceil(this.filtered().length / this.pageSize));
  pageItems = () => this.filtered().slice((this.page() - 1) * this.pageSize, this.page() * this.pageSize);
  constructor() { void this.load(); }
  count(status: string) { return this.accounts().filter(account => account.status === status).length; }
  ruleLabel(key: string) { return ({'max-accounts-per-client':'Nombre maximal de comptes par client','withdrawal-limit-mad':'Plafond de retrait (MAD)','transfer-limit-mad':'Plafond de virement (MAD)','savings-interest-rate':'Taux épargne (%)'} as Record<string,string>)[key] ?? key; }
  async load() { this.loading.set(true); this.error.set(''); try { const [accounts, rules, audit,failed,failedKyc] = await Promise.all([firstValueFrom(this.api.listForAdmin()), firstValueFrom(this.api.businessRules()), firstValueFrom(this.api.adminAudit()),firstValueFrom(this.api.failedOutbox()),firstValueFrom(this.profiles.failedKycOutbox())]); this.accounts.set(accounts); this.rules.set(rules); this.audit.set(audit);this.failedEvents.set(failed);this.failedKycEvents.set(failedKyc); } catch { this.error.set('Chargement de la supervision refusé ou indisponible. Vérifiez le rôle ADMIN.'); } finally { this.loading.set(false); } }
  async save(account: Account, status: string) { if (!account.id || account.status === status) return; if (!window.confirm(`Confirmer le passage du compte à l’état ${status} ?`)) return; try { await firstValueFrom(this.api.setAccountStatus(account.id, status as 'ACTIVE'|'SUSPENDED'|'BLOCKED'|'CLOSED')); this.message.set('Statut du compte mis à jour.'); await this.load(); } catch { this.error.set('Modification de statut impossible.'); } }
  async saveRule(rule: BusinessRule, value: string) { try { const updated = await firstValueFrom(this.api.updateBusinessRule(rule.key, value)); this.rules.update(items => items.map(item => item.key === updated.key ? updated : item)); this.message.set('Paramètre métier enregistré.'); } catch { this.error.set(`Valeur invalide ou modification refusée : ${this.ruleLabel(rule.key)}.`); } }
  async retryEvent(item:OutboxFailure,kyc:boolean){try{if(kyc)await firstValueFrom(this.profiles.retryKycOutbox(item.id));else await firstValueFrom(this.api.retryOutbox(item.id));this.message.set('Événement remis en file de livraison.');await this.load();}catch{this.error.set('Impossible de relancer cet événement.');}}
}
