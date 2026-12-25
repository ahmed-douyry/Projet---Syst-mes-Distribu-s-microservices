export type CreditStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED';
export type CreditChannel = 'ANGULAR' | 'TELEGRAM';

export interface CreditApplication {
  reference: string;
  amount: number;
  durationMonths: number;
  status: CreditStatus;
  channel: CreditChannel;
  createdAt: string;
  decidedAt?: string | null;
  decisionReason?: string | null;
  clientId?: string;
}

export interface CreateCreditRequest {
  amount: number;
  durationMonths: number;
}

export interface CreditDecision {
  decision: 'ACCEPTED' | 'REJECTED';
  reason: string;
}

export interface TelegramLinkStatus {
  linked: boolean;
  username?: string;
  firstName?: string;
  lastName?: string;
  linkedAt?: string;
}

export interface TelegramPairingCode {
  code: string;
  expiresAt: string;
}

export interface BankNotification {
  id: string;
  reference: string;
  message: string;
  createdAt: string;
  decision: 'ACCEPTED' | 'REJECTED';
  readAt?: string | null;
}

export interface CreditConfig { minAmount: number; maxAmount: number; minMonths: number; maxMonths: number; annualRate: number | null; currency: string | null; }
export interface Installment { number: number; payment: number; principal: number; interest: number; remaining: number; }
export interface CreditQuote { capital: number; months: number; annualRate: number; monthlyPayment: number; totalInterest: number; totalRepayment: number; currency: string | null; schedule: Installment[]; }
