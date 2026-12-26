let audioCtx: AudioContext | null = null;

function getCtx(): AudioContext | null {
  if (typeof window === 'undefined') return null;
  if (!audioCtx) {
    const AudioCtor = window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtor) return null;
    try {
      audioCtx = new AudioCtor();
    } catch {
      return null;
    }
  }
  if (audioCtx.state === 'suspended') {
    audioCtx.resume().catch(() => {});
  }
  return audioCtx;
}

function playTone(freq: number, endFreq: number, durationMs: number, volume = 0.08, type: OscillatorType = 'triangle'): void {
  const ctx = getCtx();
  if (!ctx) return;
  try {
    const now = ctx.currentTime;
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freq, now);
    if (endFreq !== freq) {
      osc.frequency.exponentialRampToValueAtTime(Math.max(40, endFreq), now + durationMs / 1000);
    }
    gain.gain.setValueAtTime(volume, now);
    gain.gain.exponentialRampToValueAtTime(0.001, now + durationMs / 1000);
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start(now);
    osc.stop(now + durationMs / 1000 + 0.02);
  } catch {
    // Audio playback optional
  }
}

export type FeedbackEvent = 'move' | 'capture' | 'purchase' | 'check' | 'checkmate' | 'error';

export function triggerFeedback(event: FeedbackEvent, soundEnabled: boolean, hapticsEnabled: boolean): void {
  if (soundEnabled) {
    switch (event) {
      case 'move':
        playTone(320, 220, 75, 0.06, 'sine');
        break;
      case 'capture':
        playTone(210, 95, 110, 0.1, 'triangle');
        break;
      case 'purchase':
        playTone(520, 760, 120, 0.07, 'sine');
        break;
      case 'check':
        playTone(620, 460, 140, 0.09, 'sawtooth');
        break;
      case 'checkmate':
        playTone(523, 523, 120, 0.09, 'triangle');
        setTimeout(() => playTone(659, 659, 130, 0.09, 'triangle'), 110);
        setTimeout(() => playTone(784, 784, 240, 0.1, 'triangle'), 220);
        break;
      case 'error':
        playTone(170, 120, 120, 0.08, 'square');
        break;
    }
  }
  if (hapticsEnabled && typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
    try {
      switch (event) {
        case 'move': navigator.vibrate(14); break;
        case 'capture': navigator.vibrate(28); break;
        case 'purchase': navigator.vibrate([15, 30, 20]); break;
        case 'check': navigator.vibrate([30, 40, 30]); break;
        case 'checkmate': navigator.vibrate([50, 40, 80, 40, 120]); break;
        case 'error': navigator.vibrate(35); break;
      }
    } catch {
      // Haptics optional
    }
  }
}
