import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, ElementRef, OnDestroy, OnInit, computed, effect, inject, signal, viewChild } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { catchError, debounceTime, distinctUntilChanged, firstValueFrom, map, of, startWith, Subscription, switchMap } from 'rxjs';
import { CreditApplication, CreditConfig, CreditQuote, CreditStatus } from '../model/credit.model';
import { CreditApi } from '../services/credit-api';
import { NotificationsStore } from '../services/notifications-store';

@Component({
  selector: 'app-credit', imports: [ReactiveFormsModule, DatePipe, DecimalPipe],
  templateUrl: './credit.html', styleUrl: './credit.css', changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Credit implements OnInit, OnDestroy {
  private readonly api = inject(CreditApi);
  private readonly route = inject(ActivatedRoute);
  private readonly notifications = inject(NotificationsStore);
  private readonly subscriptions = new Subscription();
  private lastRevision = 0;
  private readonly refreshEffect = effect(() => {
    const revision = this.notifications.revision();
    if (revision > this.lastRevision) { this.lastRevision = revision; void this.load(); }
  });
  readonly applications = signal<CreditApplication[]>([]);
  readonly loadState = signal<'loading' | 'ready' | 'error'>('loading');
  readonly config = signal<CreditConfig | null>(null);
  readonly quote = signal<CreditQuote | null>(null);
  readonly quoteState = signal<'idle' | 'loading' | 'ready' | 'unavailable'>('idle');
  readonly submitting = signal(false);
  readonly submitError = signal('');
  readonly submittedRef = signal('');
  readonly selected = signal<CreditApplication | null>(null);
  readonly scheduleOpen = signal(false);
  readonly query = signal('');
  readonly statusFilter = signal<'ALL' | CreditStatus>('ALL');
  readonly from = signal('');
  readonly to = signal('');
  readonly sort = signal<'date' | 'amount'>('date');
  readonly page = signal(1);
  readonly pageSize = 8;
  readonly confirmDialog = viewChild<ElementRef<HTMLDialogElement>>('confirmDialog');
  readonly form = new FormGroup({
    amount: new FormControl<number | null>(null, [Validators.required, Validators.min(1)]),
    durationMonths: new FormControl<number | null>(null, [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)]),
  });
  readonly counts = computed(() => ({
    total: this.applications().length,
    pending: this.applications().filter(item => item.status === 'PENDING').length,
    accepted: this.applications().filter(item => item.status === 'ACCEPTED').length,
    rejected: this.applications().filter(item => item.status === 'REJECTED').length,
  }));
  readonly filtered = computed(() => this.applications().filter(item =>
    (!this.query() || item.reference.toLowerCase().includes(this.query().toLowerCase())) &&
    (this.statusFilter() === 'ALL' || item.status === this.statusFilter()) &&
    (!this.from() || item.createdAt.slice(0, 10) >= this.from()) &&
    (!this.to() || item.createdAt.slice(0, 10) <= this.to()))
    .sort((a, b) => this.sort() === 'amount' ? b.amount - a.amount : b.createdAt.localeCompare(a.createdAt)));
  readonly pageCount = computed(() => Math.max(1, Math.ceil(this.filtered().length / this.pageSize)));
  readonly visible = computed(() => this.filtered().slice((Math.min(this.page(), this.pageCount()) - 1) * this.pageSize, Math.min(this.page(), this.pageCount()) * this.pageSize));
  readonly capitalPercent = computed(() => {
    const quote = this.quote();
    return quote && quote.totalRepayment > 0 ? Math.round(quote.capital / quote.totalRepayment * 100) : 100;
  });

  ngOnInit(): void {
    this.subscriptions.add(this.form.valueChanges.pipe(
      startWith(this.form.getRawValue()), debounceTime(250),
      map(() => ({ amount: Number(this.form.controls.amount.value), durationMonths: Number(this.form.controls.durationMonths.value) })),
      distinctUntilChanged((a, b) => a.amount === b.amount && a.durationMonths === b.durationMonths),
      switchMap(request => {
        if (this.config()?.annualRate == null || this.form.invalid) { this.quote.set(null); this.quoteState.set(this.config()?.annualRate === null ? 'unavailable' : 'idle'); return of(null); }
        this.quoteState.set('loading');
        return this.api.simulate(request).pipe(catchError(() => { this.quoteState.set('unavailable'); return of(null); }));
      }),
    ).subscribe(quote => { if (quote) { this.quote.set(quote); this.quoteState.set('ready'); } }));
    this.subscriptions.add(this.route.queryParamMap.subscribe(params => {
      const reference = params.get('reference');
      if (reference) { const item = this.applications().find(value => value.reference === reference); if (item) this.selected.set(item); }
    }));
    void this.load();
    void this.loadConfig();
  }
  ngOnDestroy(): void { this.subscriptions.unsubscribe(); }

  async loadConfig(): Promise<void> {
    try {
      const config = await firstValueFrom(this.api.config());
      this.config.set(config);
      this.form.controls.amount.setValidators([Validators.required, Validators.min(config.minAmount), Validators.max(config.maxAmount)]);
      this.form.controls.durationMonths.setValidators([Validators.required, Validators.min(config.minMonths), Validators.max(config.maxMonths), Validators.pattern(/^\d+$/)]);
      this.form.controls.amount.setValue(this.form.controls.amount.value ?? config.minAmount);
      this.form.controls.durationMonths.setValue(this.form.controls.durationMonths.value ?? config.minMonths);
      if (config.annualRate === null) this.quoteState.set('unavailable');
    } catch { this.quoteState.set('unavailable'); }
  }

  async load(): Promise<void> {
    this.loadState.set('loading');
    try {
      this.applications.set(await firstValueFrom(this.api.mine()));
      const reference = this.route.snapshot.queryParamMap.get('reference');
      if (reference) this.selected.set(this.applications().find(item => item.reference === reference) ?? null);
      this.loadState.set('ready');
    } catch { this.loadState.set('error'); }
  }

  rangeChanged(field: 'amount' | 'durationMonths', event: Event): void {
    const value = Number((event.target as HTMLInputElement).value);
    if (field === 'amount') this.form.controls.amount.setValue(value);
    else this.form.controls.durationMonths.setValue(value);
  }
  filterChanged(field: 'query' | 'status' | 'from' | 'to' | 'sort', event: Event): void {
    const value = (event.target as HTMLInputElement | HTMLSelectElement).value;
    if (field === 'query') this.query.set(value);
    else if (field === 'status' && ['ALL', 'PENDING', 'ACCEPTED', 'REJECTED'].includes(value)) this.statusFilter.set(value as 'ALL' | CreditStatus);
    else if (field === 'from') this.from.set(value);
    else if (field === 'to') this.to.set(value);
    else if (field === 'sort' && (value === 'date' || value === 'amount')) this.sort.set(value);
    this.page.set(1);
  }
  confirmDeposit(): void { this.form.markAllAsTouched(); if (this.form.invalid || this.submitting()) return; this.confirmDialog()?.nativeElement.showModal(); }
  closeConfirmation(): void { this.confirmDialog()?.nativeElement.close(); }
  async submit(): Promise<void> {
    if (this.form.invalid || this.submitting()) return;
    this.submitting.set(true); this.submitError.set('');
    try {
      const { amount, durationMonths } = this.form.getRawValue();
      const saved = await firstValueFrom(this.api.create({ amount: Number(amount), durationMonths: Number(durationMonths) }));
      this.submittedRef.set(saved.reference); this.closeConfirmation(); await this.load();
    } catch { this.submitError.set('Le dépôt a échoué. Vérifiez les limites et réessayez.'); this.closeConfirmation(); }
    finally { this.submitting.set(false); }
  }
  async downloadPdf(): Promise<void> {
    if (!this.quote()) return;
    try {
      const value = this.form.getRawValue();
      const blob = await firstValueFrom(this.api.simulationPdf({ amount: Number(value.amount), durationMonths: Number(value.durationMonths) }));
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a'); link.href = url; link.download = 'simulation-ebank.pdf'; link.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch { this.submitError.set('Le téléchargement de la simulation a échoué. Réessayez.'); }
  }
  statusLabel(status: CreditStatus): string { return { PENDING: 'En attente', ACCEPTED: 'Acceptée', REJECTED: 'Refusée' }[status]; }
}
