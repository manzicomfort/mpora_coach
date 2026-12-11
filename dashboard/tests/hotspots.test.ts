import { describe, expect, it } from 'vitest';
import { aggregate, severity, summarize, type MporaEvent } from '../src/lib/hotspots';
import { generateMock, MOCK_CLUSTERS } from '../src/lib/mock';

const ev = (over: Partial<MporaEvent>): MporaEvent => ({
  type: 'violation', lat: 0.3586, lon: 32.5637, limitKmh: 50, speedKmh: 70, ts: 0, ...over,
});

describe('aggregate', () => {
  it('groups nearby events into one cell', () => {
    const h = aggregate([ev({}), ev({ lat: 0.3587 }), ev({ lon: 32.5638 })]);
    expect(h).toHaveLength(1);
    expect(h[0].violations).toBe(3);
  });

  it('keeps far apart events in separate cells', () => {
    expect(aggregate([ev({}), ev({ lat: 0.31, lon: 32.5 })])).toHaveLength(2);
  });

  it('weights incorrect-limit reports more than violations', () => {
    const [h] = aggregate([ev({}), ev({ type: 'report' })]);
    expect(h.violations).toBe(1);
    expect(h.reports).toBe(1);
    expect(h.score).toBe(1 + 3);
  });

  it('ranks the highest score first and records the worst overspeed', () => {
    const quiet = ev({ lat: 0.3, lon: 32.5, speedKmh: 55 });
    const busy = [ev({ speedKmh: 62 }), ev({ speedKmh: 81 }), ev({})];
    const h = aggregate([quiet, ...busy]);
    expect(h[0].violations).toBe(3);
    expect(h[0].maxOverKmh).toBe(31);
  });

  it('ignores events without valid coordinates', () => {
    expect(aggregate([ev({ lat: NaN })])).toHaveLength(0);
  });
});

describe('summarize and severity', () => {
  it('counts types', () => {
    expect(summarize([ev({}), ev({ type: 'report' }), ev({})])).toEqual({ total: 3, violations: 2, reports: 1 });
  });

  it('bands scores', () => {
    expect(severity(10, 10)).toBe('high');
    expect(severity(5, 10)).toBe('medium');
    expect(severity(1, 10)).toBe('low');
    expect(severity(0, 0)).toBe('low');
  });
});

describe('mock data', () => {
  it('is repeatable for the same seed', () => {
    expect(generateMock(50, 7, 1000)).toEqual(generateMock(50, 7, 1000));
  });

  it('puts the biggest hotspot at a known Kampala cluster', () => {
    const [top] = aggregate(generateMock(600, 42, 0));
    const near = MOCK_CLUSTERS.some((c) => Math.abs(c.lat - top.lat) < 0.006 && Math.abs(c.lon - top.lon) < 0.006);
    expect(near).toBe(true);
  });
});
