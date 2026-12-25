import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { CreditApplication, CreditStatus } from '../model/credit.model';
import { CreditApi } from '../services/credit-api';
import { AccountsApi, OpeningDecision, ReviewOpening } from '../services/accounts-api';
import { KycDecision, KycReview, Profile, ProfileApi } from '../services/profile-api';

@Component({
  selector: 'app-advisor',
  imports: [DatePipe, DecimalPipe, ReactiveFormsModule],
  templateUrl: './advisor.html',
  styleUrl: './advisor.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Advisor implements OnInit {
  private readonly api = inject(CreditApi);
  private readonly accountsApi=inject(AccountsApi);private readonly profileApi=inject(ProfileApi);
  readonly openingRequests=signal<ReviewOpening[]>([]);readonly kycRequests=signal<KycReview[]>([]);readonly recentOpenings=signal<ReviewOpening[]>([]);readonly recentKyc=signal<KycReview[]>([]);readonly openingHistory=signal<Record<string,OpeningDecision[]>>({});readonly kycHistory=signal<Record<number,KycDecision[]>>({});readonly customerDetail=signal<Profile|null>(null);readonly expandedHistory=signal('');readonly reviewReason=signal('');readonly reviewBusy=signal('');readonly reviewError=signal('');
  readonly applications = signal<CreditApplication[]>([]);
  readonly loadState = signal<'loading' | 'ready' | 'error'>('loading');
  readonly from = signal('');
  readonly to = signal('');
  readonly query = signal('');
  readonly statusFilter = signal<'ALL' | CreditStatus>('ALL');
  readonly page = signal(1);
  readonly pageSize = 8;
  readonly deciding = signal(false);
  readonly decisionError = signal('');
  readonly selected = signal<CreditApplication | null>(null);
  readonly decision = signal<'ACCEPTED' | 'REJECTED'>('ACCEPTED');
  readonly reason = new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.minLength(3)] });
  readonly decisionDialog = viewChild<ElementRef<HTMLDialogElement>>('decisionDialog');

  readonly pendingCount = computed(() => this.applications().filter((item) => item.status === 'PENDING').length);
  readonly acceptedCount = computed(() => this.applications().filter((item) => item.status === 'ACCEPTED').length);
  readonly rejectedCount = computed(() => this.applications().filter((item) => item.status === 'REJECTED').length);
  readonly averageDecisionHours = computed(() => {
    const durations = this.applications()
      .filter((item) => item.decidedAt && item.createdAt)
      .map((item) => (Date.parse(item.decidedAt!) - Date.parse(item.createdAt)) / 3_600_000)
      .filter((hours) => Number.isFinite(hours) && hours >= 0);
    return durations.length ? durations.reduce((sum, hours) => sum + hours, 0) / durations.length : null;
  });
  readonly filtered = computed(() => {
    const query = this.query().trim().toLocaleLowerCase('fr');
    return this.applications().filter((item) =>
      (this.statusFilter() === 'ALL' || item.status === this.statusFilter()) &&
      (!query || [item.reference, item.clientId, item.channel].some((value) => (value ?? '').toLocaleLowerCase('fr').includes(query))),
    );
  });
  readonly pageCount = computed(() => Math.max(1, Math.ceil(this.filtered().length / this.pageSize)));
  readonly currentPage = computed(() => Math.min(this.page(), this.pageCount()));
  readonly visible = computed(() => this.filtered().slice((this.currentPage() - 1) * this.pageSize, this.currentPage() * this.pageSize));
  readonly resolvedOpenings = computed(() => this.recentOpenings().filter(item => item.status !== 'PENDING'));
  readonly resolvedKyc = computed(() => this.recentKyc().filter(item => item.kycStatus === 'VERIFIED' || item.kycStatus === 'REJECTED'));
  readonly decisionChart = computed(() => [
    { label: 'En attente', value: this.openingRequests().length + this.kycRequests().length, tone: 'pending' },
    { label: 'Acceptées', value: this.recentOpenings().filter(item => item.status === 'APPROVED').length + this.recentKyc().filter(item => item.kycStatus === 'VERIFIED').length, tone: 'accepted' },
    { label: 'Refusées', value: this.recentOpenings().filter(item => item.status === 'REJECTED').length + this.recentKyc().filter(item => item.kycStatus === 'REJECTED').length, tone: 'rejected' },
  ]);
  readonly hasDecisionData = computed(() => this.decisionChart().some(item => item.value > 0));

  chartHeight(value: number): number {
    const peak = Math.max(...this.decisionChart().map(item => item.value), 1);
    return value ? Math.max(8, Math.round(value / peak * 100)) : 0;
  }

  ngOnInit(): void {
    void this.load();
    void this.loadBankReviews();
  }

  async loadBankReviews():Promise<void>{this.reviewError.set('');try{const [r,k,allOpenings,allKyc]=await Promise.all([firstValueFrom(this.accountsApi.pendingForAdvisor()),firstValueFrom(this.profileApi.pendingKyc()),firstValueFrom(this.accountsApi.recentForAdvisor()),firstValueFrom(this.profileApi.recentKyc())]);this.openingRequests.set(r);this.kycRequests.set(k);this.recentOpenings.set(allOpenings);this.recentKyc.set(allKyc);}catch{this.reviewError.set('Impossible de charger les dossiers KYC et comptes.');}}
  async showOpeningHistory(item:ReviewOpening):Promise<void>{if(this.expandedHistory()==='opening-'+item.id){this.expandedHistory.set('');return;}this.expandedHistory.set('opening-'+item.id);try{this.openingHistory.update(value=>({...value,[item.id]:value[item.id]??[]}));this.openingHistory.update(value=>({...value,[item.id]:[]}));const history=await firstValueFrom(this.accountsApi.openingHistory(item.id));this.openingHistory.update(value=>({...value,[item.id]:history}));}catch{this.reviewError.set('Historique bancaire indisponible.');}}
  async showKycHistory(item:KycReview):Promise<void>{if(this.expandedHistory()==='kyc-'+item.id){this.expandedHistory.set('');return;}this.expandedHistory.set('kyc-'+item.id);try{const history=await firstValueFrom(this.profileApi.kycHistory(item.id));this.kycHistory.update(value=>({...value,[item.id]:history}));}catch{this.reviewError.set('Historique KYC indisponible.');}}
  async showCustomer(subject?:string):Promise<void>{if(!subject)return;this.customerDetail.set(null);try{this.customerDetail.set(await firstValueFrom(this.profileApi.customerBySubject(subject)));}catch{this.reviewError.set('Le dossier client autorisé est indisponible.');}}
  async decideOpening(item:ReviewOpening,status:'APPROVED'|'REJECTED'):Promise<void>{const reason=status==='REJECTED'?this.reviewReason().trim():'';if(status==='REJECTED'&&!reason){this.reviewError.set('Le motif de refus est obligatoire.');return;}if(!window.confirm(status==='APPROVED'?'Confirmer l’approbation et la création du compte ?':'Confirmer le refus de cette demande ?'))return;this.reviewBusy.set(item.id);try{await firstValueFrom(this.accountsApi.decideOpening(item.id,status,reason));this.reviewReason.set('');await this.loadBankReviews();}catch{this.reviewError.set('La décision de compte a échoué ou a déjà été prise.');}finally{this.reviewBusy.set('');}}
  async decideKyc(item:KycReview,status:'VERIFIED'|'REJECTED'):Promise<void>{const reason=status==='REJECTED'?this.reviewReason().trim():'';if(status==='REJECTED'&&!reason){this.reviewError.set('Le motif de refus est obligatoire.');return;}if(!window.confirm(status==='VERIFIED'?'Confirmer la validation KYC ?':'Confirmer le refus KYC ?'))return;this.reviewBusy.set('kyc-'+item.id);try{await firstValueFrom(this.profileApi.decideKyc(item.id,status,reason));this.reviewReason.set('');await this.loadBankReviews();}catch{this.reviewError.set('La décision KYC a échoué ou a déjà été prise.');}finally{this.reviewBusy.set('');}}

  async load(): Promise<void> {
    this.loadState.set('loading');
    try {
      this.applications.set(await firstValueFrom(this.api.advisorList(this.from() ? new Date(this.from()).toISOString() : undefined, this.to() ? new Date(this.to()).toISOString() : undefined)));
      this.page.set(1);
      this.loadState.set('ready');
    } catch {
      this.loadState.set('error');
    }
  }

  updateQuery(value: string): void { this.query.set(value); this.page.set(1); }
  updateStatus(value: string): void { this.statusFilter.set(value as 'ALL' | CreditStatus); this.page.set(1); }
  updatePeriod(from: string, to: string): void { this.from.set(from); this.to.set(to); void this.load(); }

  openDecision(item: CreditApplication, decision: 'ACCEPTED' | 'REJECTED'): void {
    if (item.status !== 'PENDING') return;
    this.selected.set(item);
    this.decision.set(decision);
    this.reason.reset();
    this.decisionError.set('');
    this.decisionDialog()?.nativeElement.showModal();
  }

  closeDecision(): void {
    this.decisionDialog()?.nativeElement.close();
    this.selected.set(null);
  }

  async submitDecision(): Promise<void> {
    this.reason.markAsTouched();
    const item = this.selected();
    if (!item || this.reason.invalid || this.reason.value.trim().length < 3 || this.deciding()) return;
    this.deciding.set(true);
    this.decisionError.set('');
    try {
      await firstValueFrom(this.api.decide(item.reference, { decision: this.decision(), reason: this.reason.value.trim() }));
      this.closeDecision();
      await this.load();
    } catch {
      this.decisionError.set('La décision n’a pas pu être enregistrée. Réessayez.');
    } finally {
      this.deciding.set(false);
    }
  }

  statusLabel(status: CreditStatus): string {
    return { PENDING: 'En attente', ACCEPTED: 'Acceptée', REJECTED: 'Refusée' }[status];
  }
}
