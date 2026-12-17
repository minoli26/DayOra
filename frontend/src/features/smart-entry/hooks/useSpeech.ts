import { useCallback, useEffect, useRef, useState } from 'react';

/** Minimal typing for the Web Speech API, which TypeScript's DOM lib does not ship. */
interface SpeechRecognitionLike {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  continuous: boolean;
  start(): void;
  stop(): void;
  abort(): void;
  onresult: ((e: { results: ArrayLike<ArrayLike<{ transcript: string }> & { isFinal: boolean }> }) => void) | null;
  onerror: ((e: { error: string }) => void) | null;
  onend: (() => void) | null;
}
type RecognitionCtor = new () => SpeechRecognitionLike;

function recognitionCtor(): RecognitionCtor | null {
  if (typeof window === 'undefined') return null;
  const w = window as unknown as { SpeechRecognition?: RecognitionCtor; webkitSpeechRecognition?: RecognitionCtor };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null;
}

const ERRORS: Record<string, string> = {
  'not-allowed': 'Microphone access was blocked. Allow it in the browser to use voice entry.',
  'no-speech': "Didn't hear anything. Try again a little closer to the mic.",
  'audio-capture': 'No microphone was found.',
  network: 'Voice recognition needs an internet connection in this browser.',
};

/** E08-06: speech to text in the browser (Chrome, Edge, Safari). Nothing is recorded on our server. */
export function useSpeech(onText: (text: string) => void) {
  const Ctor = recognitionCtor();
  const [listening, setListening] = useState(false);
  const [interim, setInterim] = useState('');
  const [error, setError] = useState<string | null>(null);
  const rec = useRef<SpeechRecognitionLike | null>(null);
  const callback = useRef(onText);
  useEffect(() => {
    callback.current = onText;
  });

  useEffect(() => () => rec.current?.abort(), []);

  const start = useCallback(() => {
    if (!Ctor) return;
    setError(null);
    setInterim('');
    const r = new Ctor();
    r.lang = 'en-GB';
    r.interimResults = true;
    r.maxAlternatives = 1;
    r.continuous = false;
    r.onresult = (e) => {
      let text = '';
      let final = false;
      for (let i = 0; i < e.results.length; i++) {
        text += e.results[i][0].transcript;
        final = final || e.results[i].isFinal;
      }
      if (final) {
        setInterim('');
        callback.current(text.trim());
      } else {
        setInterim(text);
      }
    };
    r.onerror = (e) => setError(ERRORS[e.error] ?? 'Voice recognition stopped. Please try again.');
    r.onend = () => setListening(false);
    rec.current = r;
    r.start();
    setListening(true);
  }, [Ctor]);

  const stop = useCallback(() => rec.current?.stop(), []);

  return { supported: Ctor !== null, listening, interim, error, start, stop };
}
