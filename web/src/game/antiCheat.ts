import type { SecurityEvent, SecurityViolationLevel } from './models.ts';

export class AntiCheatGuard {
  private events: SecurityEvent[] = [];
  private rejectedCount = 0;

  get auditLog(): SecurityEvent[] {
    return this.events.slice();
  }

  get rejectedAttempts(): number {
    return this.rejectedCount;
  }

  get statusLevel(): SecurityViolationLevel {
    if (this.rejectedCount >= 10) return 'UNDER_REVIEW';
    if (this.rejectedCount >= 5) return 'RESTRICTED';
    if (this.rejectedCount >= 2) return 'WARNING';
    return 'CLEAN';
  }

  recordValid(sequenceNumber: number, notation: string): SecurityEvent {
    const event: SecurityEvent = {
      sequenceNumber,
      actionSummary: notation,
      valid: true,
      detail: 'Validated by rules engine',
      timestampMillis: Date.now(),
    };
    this.events.push(event);
    if (this.events.length > 100) this.events.shift();
    return event;
  }

  recordRejected(sequenceNumber: number, code: string, reason: string): SecurityEvent {
    this.rejectedCount++;
    const event: SecurityEvent = {
      sequenceNumber,
      actionSummary: code,
      valid: false,
      detail: reason,
      timestampMillis: Date.now(),
    };
    this.events.push(event);
    if (this.events.length > 100) this.events.shift();
    return event;
  }

  reset(): void {
    this.events = [];
    this.rejectedCount = 0;
  }
}
