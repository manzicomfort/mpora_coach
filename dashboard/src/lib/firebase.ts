import { initializeApp } from 'firebase/app';
import { getAuth, signInAnonymously } from 'firebase/auth';
import { collection, getFirestore, limit, onSnapshot, orderBy, query } from 'firebase/firestore';
import type { MporaEvent } from './hotspots';

const cfg = {
  apiKey: import.meta.env.PUBLIC_FIREBASE_API_KEY,
  authDomain: import.meta.env.PUBLIC_FIREBASE_AUTH_DOMAIN,
  projectId: import.meta.env.PUBLIC_FIREBASE_PROJECT_ID,
  appId: import.meta.env.PUBLIC_FIREBASE_APP_ID,
};

export const firebaseConfigured = Boolean(cfg.apiKey && cfg.projectId);

/** Live subscription to the newest events. Returns an unsubscribe function. */
export async function subscribeEvents(
  onData: (events: MporaEvent[]) => void,
  onError: (message: string) => void,
  max = 2000,
): Promise<() => void> {
  const app = initializeApp(cfg);
  await signInAnonymously(getAuth(app));
  const q = query(collection(getFirestore(app), 'events'), orderBy('ts', 'desc'), limit(max));
  return onSnapshot(
    q,
    (snap) => {
      onData(
        snap.docs.map((d) => {
          const x = d.data();
          return {
            type: x.type === 'report' ? 'report' : 'violation',
            lat: Number(x.lat),
            lon: Number(x.lon),
            limitKmh: x.limitKmh,
            speedKmh: x.speedKmh,
            reportedLimit: x.reportedLimit,
            mock: Boolean(x.mock),
            ts: x.ts?.toMillis?.() ?? Date.now(),
          } satisfies MporaEvent;
        }),
      );
    },
    (err) => onError(err.message),
  );
}
