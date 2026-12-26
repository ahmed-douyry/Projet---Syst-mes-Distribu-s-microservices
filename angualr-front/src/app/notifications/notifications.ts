import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { BankNotification } from '../model/credit.model';
import { NotificationsStore } from '../services/notifications-store';

@Component({
  selector: 'app-notifications',
  imports: [DatePipe],
  templateUrl: './notifications.html',
  styleUrl: './notifications.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Notifications {
  readonly store = inject(NotificationsStore);
  private readonly router = inject(Router);
  readonly tab = signal<'all' | 'unread' | 'read'>('all');
  readonly visible = computed(() => this.store.items().filter(item =>
    this.tab() === 'all' || (this.tab() === 'unread' ? !item.readAt : !!item.readAt)));
  readonly groups = computed(() => {
    const items = this.visible();
    return ['Aujourd’hui', 'Hier', 'Cette semaine', 'Plus anciennes'].map(label => ({
      label, items: items.filter(item => this.groupFor(item.createdAt) === label),
    })).filter(group => group.items.length);
  });

  async open(item: BankNotification): Promise<void> {
    if (!item.readAt) await this.store.markRead(item.id);
    if (item.decision === 'ACCEPTED' || item.decision === 'REJECTED') {
      await this.router.navigate(['/credit'], { queryParams: { reference: item.reference } });
    } else if (item.decision.startsWith('Kyc')) {
      await this.router.navigate(['/profile']);
    } else if (item.decision.startsWith('AccountOpening') || item.decision === 'BankAccountCreated' || item.decision === 'BankAccountActivated') {
      await this.router.navigate([item.decision === 'AccountOpeningApproved' || item.decision === 'BankAccountCreated' || item.decision === 'BankAccountActivated' ? '/accounts' : '/profile']);
    } else {
      await this.router.navigate(['/accounts']);
    }
  }

  title(type: string): string {
    return ({
      ACCEPTED: 'Demande de crédit acceptée', REJECTED: 'Demande de crédit refusée',
      AccountOpeningRequested: 'Demande de compte envoyée', AccountOpeningApproved: 'Compte approuvé',
      AccountOpeningRejected: 'Demande de compte refusée', AccountOpeningCancelled: 'Demande de compte annulée',
      BankAccountCreated: 'Compte créé', BankAccountActivated: 'Compte activé', AccountActivated: 'Compte réactivé',
      AccountSuspended: 'Compte suspendu', AccountBlocked: 'Compte bloqué', AccountClosed: 'Compte clôturé',
      KycSubmitted: 'Dossier KYC transmis', KycApproved: 'Identité vérifiée', KycRejected: 'Correction KYC demandée', KycReset: 'Dossier KYC à compléter',
      CustomerProfileCreated: 'Espace client prêt',
    } as Record<string, string>)[type] ?? 'Mise à jour eBank';
  }
  isRejected(type: string): boolean { return type === 'REJECTED' || type.endsWith('Rejected'); }
  isSuccess(type: string): boolean { return type === 'ACCEPTED' || type.endsWith('Approved') || type.endsWith('Created') || type.endsWith('Activated'); }

  groupFor(date: string): string {
    const today = new Date();
    const event = new Date(date);
    const todayStart = new Date(today.getFullYear(), today.getMonth(), today.getDate()).getTime();
    const eventStart = new Date(event.getFullYear(), event.getMonth(), event.getDate()).getTime();
    const days = Math.round((todayStart - eventStart) / 86400000);
    return days <= 0 ? 'Aujourd’hui' : days === 1 ? 'Hier' : days < 7 ? 'Cette semaine' : 'Plus anciennes';
  }

  elapsed(date: string): string {
    const minutes = Math.max(0, Math.floor((Date.now() - new Date(date).getTime()) / 60000));
    return minutes < 60 ? `il y a ${minutes} min` : minutes < 1440 ? `il y a ${Math.floor(minutes / 60)} h` : `il y a ${Math.floor(minutes / 1440)} j`;
  }
}
