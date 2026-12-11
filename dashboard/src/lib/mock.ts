import type { MporaEvent } from './hotspots';

/** Clusters near the high-risk Kampala locations named in the 2025 road safety report. */
export const MOCK_CLUSTERS = [
  { name: 'Bwaise Roundabout (Northern Bypass)', lat: 0.3586, lon: 32.5637, weight: 5 },
  { name: 'Kyebando / Nsooba (Northern Bypass)', lat: 0.3664, lon: 32.5846, weight: 4 },
  { name: 'Masanafu Roundabout', lat: 0.3272, lon: 32.5316, weight: 3 },
  { name: 'Busega Roundabout', lat: 0.3158, lon: 32.5278, weight: 3 },
  { name: "Queen's Way - Katwe Road", lat: 0.3002, lon: 32.5691, weight: 2 },
  { name: 'Jinja Road, Nakawa', lat: 0.3291, lon: 32.6153, weight: 4 },
  { name: 'John Stone Road, Mbarara', lat: -0.6105, lon: 30.6560, weight: 4 },
  { name: 'Isingiro Road, Mbarara', lat: -0.6380, lon: 30.6680, weight: 3 },
];

/** Small seeded generator so the demo and the tests are repeatable. */
export function mulberry32(seed: number) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export function generateMock(count = 400, seed = 42, now = Date.now()): MporaEvent[] {
  const rnd = mulberry32(seed);
  const totalWeight = MOCK_CLUSTERS.reduce((s, c) => s + c.weight, 0);
  const out: MporaEvent[] = [];
  for (let i = 0; i < count; i++) {
    let pick = rnd() * totalWeight;
    let c = MOCK_CLUSTERS[0];
    for (const k of MOCK_CLUSTERS) {
      pick -= k.weight;
      if (pick <= 0) {
        c = k;
        break;
      }
    }
    const limit = [30, 50, 50, 80][Math.floor(rnd() * 4)];
    const isReport = rnd() < 0.18;
    out.push({
      type: isReport ? 'report' : 'violation',
      lat: c.lat + (rnd() - 0.5) * 0.004,
      lon: c.lon + (rnd() - 0.5) * 0.004,
      limitKmh: limit,
      speedKmh: isReport ? undefined : limit + 11 + Math.round(rnd() * 25),
      reportedLimit: isReport ? [30, 50, 60][Math.floor(rnd() * 3)] : undefined,
      mock: true,
      ts: now - Math.floor(rnd() * 14 * 24 * 3600 * 1000),
    });
  }
  return out;
}
