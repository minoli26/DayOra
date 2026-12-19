import type { AlarmSound } from './api';

/** Notes of one pattern: [frequency in Hz, start, length] in seconds. Generated, so no audio files are needed. */
const PATTERNS: Record<AlarmSound, { wave: OscillatorType; length: number; notes: [number, number, number][] }> = {
  CLASSIC: { wave: 'square', length: 1.2, notes: [[880, 0, 0.12], [880, 0.2, 0.12], [880, 0.4, 0.12], [880, 0.6, 0.12]] },
  CHIME: { wave: 'sine', length: 2, notes: [[659, 0, 0.6], [523, 0.5, 0.6], [784, 1, 0.8]] },
  DIGITAL: { wave: 'sawtooth', length: 1, notes: [[1200, 0, 0.08], [1500, 0.12, 0.08], [1200, 0.24, 0.08]] },
  GENTLE: { wave: 'sine', length: 3, notes: [[392, 0, 1.2], [494, 0.9, 1.2], [587, 1.8, 1.1]] },
};

export const SOUND_LABELS: Record<AlarmSound, string> = {
  CLASSIC: 'Classic beep', CHIME: 'Chime', DIGITAL: 'Digital', GENTLE: 'Gentle',
};

/** Plays the sound `repeats` times; returns a function that stops it. */
export function playSound(sound: AlarmSound, repeats = 1): () => void {
  if (typeof AudioContext === 'undefined') return () => {};
  const ctx = new AudioContext();
  void ctx.resume();
  const p = PATTERNS[sound];
  for (let i = 0; i < repeats; i += 1) {
    for (const [freq, start, length] of p.notes) {
      const at = ctx.currentTime + 0.05 + i * p.length + start;
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = p.wave;
      osc.frequency.value = freq;
      gain.gain.setValueAtTime(0, at);
      gain.gain.linearRampToValueAtTime(0.25, at + 0.02);
      gain.gain.exponentialRampToValueAtTime(0.001, at + length);
      osc.connect(gain).connect(ctx.destination);
      osc.start(at);
      osc.stop(at + length + 0.05);
    }
  }
  const stop = () => { if (ctx.state !== 'closed') void ctx.close(); };
  const timer = window.setTimeout(stop, (repeats * p.length + 0.5) * 1000);
  return () => { window.clearTimeout(timer); stop(); };
}

export const repeatsFor = (sound: AlarmSound, seconds: number) => Math.ceil(seconds / PATTERNS[sound].length);
