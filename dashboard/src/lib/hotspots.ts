export type EventType = 'violation' | 'report';

/** One Firestore document from the `events` collection (no user id: anonymous by design). */
export interface MporaEvent {
  type: EventType;
  lat: number;
  lon: number;
  limitKmh?: number;
  speedKmh?: number;
  reportedLimit?: number;
  mock?: boolean;
  /** milliseconds since epoch */
  ts: number;
}

export interface Hotspot {
  id: string;
  lat: number;
  lon: number;
  violations: number;
  reports: number;
  /** violations + 3 x incorrect-limit reports */
  score: number;
  /** worst speed over the limit seen in this cell, km/h */
  maxOverKmh: number;
}

export const REPORT_WEIGHT = 3;
/** About 220 m of latitude. */
export const DEFAULT_CELL_DEG = 0.002;

/** Group events into grid cells and rank the cells. Pure function, covered by tests. */
export function aggregate(events: MporaEvent[], cellDeg = DEFAULT_CELL_DEG): Hotspot[] {
  const cells = new Map<string, Hotspot>();
  for (const e of events) {
    if (!Number.isFinite(e.lat) || !Number.isFinite(e.lon)) continue;
    const iy = Math.floor(e.lat / cellDeg);
    const ix = Math.floor(e.lon / cellDeg);
    const id = `${iy}:${ix}`;
    let h = cells.get(id);
    if (!h) {
      h = {
        id,
        lat: round6((iy + 0.5) * cellDeg),
        lon: round6((ix + 0.5) * cellDeg),
        violations: 0,
        reports: 0,
        score: 0,
        maxOverKmh: 0,
      };
      cells.set(id, h);
    }
    if (e.type === 'violation') {
      h.violations += 1;
      if (e.speedKmh != null && e.limitKmh != null) {
        h.maxOverKmh = Math.max(h.maxOverKmh, Math.round(e.speedKmh - e.limitKmh));
      }
    } else {
      h.reports += 1;
    }
    h.score = h.violations + REPORT_WEIGHT * h.reports;
  }
  return [...cells.values()].sort((a, b) => b.score - a.score || a.id.localeCompare(b.id));
}

export function summarize(events: MporaEvent[]) {
  const violations = events.filter((e) => e.type === 'violation').length;
  const reports = events.length - violations;
  return { total: events.length, violations, reports };
}

/** Severity band used to colour hotspots on the map. */
export function severity(score: number, max: number): 'low' | 'medium' | 'high' {
  if (max <= 0) return 'low';
  const r = score / max;
  return r >= 0.66 ? 'high' : r >= 0.33 ? 'medium' : 'low';
}

function round6(n: number) {
  return Math.round(n * 1e6) / 1e6;
}
