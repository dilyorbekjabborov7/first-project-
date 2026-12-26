import assert from 'node:assert/strict';
import test from 'node:test';
import {
  buildCreateUserProfilePayload,
  buildLeaderboardPayload,
  buildMatchHistoryPayload,
  buildSettingsUpdatePayload,
  computeSeasonPointsGain,
  mapDocToLeaderboardEntry,
  mapDocToMatchHistory,
  mapDocToUserProfile,
  sanitizeDisplayName,
  sanitizePhotoUrl,
} from '../src/data/accountMapping.ts';

test('sanitizeDisplayName collapses whitespace, enforces 2..30 chars', () => {
  assert.equal(sanitizeDisplayName('   Magnus   Carlsen   '), 'Magnus Carlsen');
  assert.equal(sanitizeDisplayName('A'), 'Royal Player');
  assert.equal(sanitizeDisplayName(''), 'Royal Player');
  assert.equal(sanitizeDisplayName(null), 'Royal Player');
  assert.equal(sanitizeDisplayName('X'.repeat(50)).length, 30);
});

test('sanitizePhotoUrl allows only https URLs up to 500 chars', () => {
  assert.equal(
    sanitizePhotoUrl('https://lh3.googleusercontent.com/a/avatar123'),
    'https://lh3.googleusercontent.com/a/avatar123'
  );
  assert.equal(sanitizePhotoUrl('http://example.com/avatar.png'), undefined);
  assert.equal(sanitizePhotoUrl('javascript:alert(1)'), undefined);
  assert.equal(sanitizePhotoUrl('not-a-url'), undefined);
  assert.equal(sanitizePhotoUrl(`https://example.com/${'a'.repeat(500)}`), undefined);
});

test('buildCreateUserProfilePayload omits null/empty optionals per firestore.rules', () => {
  const payload = buildCreateUserProfilePayload({
    userId: 'uid_abc',
    displayName: 'Elena',
    email: null,
    photoUrl: 'http://insecure.example/img.png',
  });
  assert.equal(payload.userId, 'uid_abc');
  assert.equal(payload.displayName, 'Elena');
  assert.equal(payload.rating, 1200);
  assert.equal('email' in payload, false);
  assert.equal('photoUrl' in payload, false);
  assert.equal(payload.boardTheme, 'ROYAL_MIDNIGHT');
});

test('mapDocToUserProfile preserves existing Android rating, stats, avatar, and settings', () => {
  const profile = mapDocToUserProfile('uid_android_1', {
    userId: 'uid_android_1',
    displayName: 'Grandmaster Kai',
    email: 'kai@example.com',
    photoUrl: 'https://lh3.googleusercontent.com/a/kai',
    rating: 1742,
    tier: 'ROOK',
    wins: 48,
    losses: 19,
    draws: 5,
    seasonPoints: 860,
    soundEnabled: false,
    hapticsEnabled: true,
    boardTheme: 'EMERALD_COURT',
    showHints: false,
    showCoordinates: true,
    autoFlipLocal: false,
  });
  assert.equal(profile.userId, 'uid_android_1');
  assert.equal(profile.displayName, 'Grandmaster Kai');
  assert.equal(profile.email, 'kai@example.com');
  assert.equal(profile.photoUrl, 'https://lh3.googleusercontent.com/a/kai');
  assert.equal(profile.rating, 1742);
  assert.equal(profile.wins, 48);
  assert.equal(profile.losses, 19);
  assert.equal(profile.draws, 5);
  assert.equal(profile.seasonPoints, 860);
  assert.equal(profile.soundEnabled, false);
  assert.equal(profile.boardTheme, 'EMERALD_COURT');
  assert.equal(profile.showHints, false);
  assert.equal(profile.autoFlipLocal, false);
});

test('buildLeaderboardPayload never leaks email and omits invalid photoUrl', () => {
  const payload = buildLeaderboardPayload({
    id: 'uid_1',
    userId: 'uid_1',
    displayName: 'Aria',
    email: 'secret@example.com',
    photoUrl: null,
    rating: 1520,
    tier: 'BISHOP',
    wins: 12,
    losses: 4,
    draws: 1,
    seasonPoints: 340,
    soundEnabled: true,
    hapticsEnabled: true,
    boardTheme: 'ROYAL_MIDNIGHT',
    showHints: true,
    showCoordinates: true,
    autoFlipLocal: true,
  });
  assert.equal('email' in payload, false);
  assert.equal('photoUrl' in payload, false);
  assert.equal(payload.rating, 1520);
  assert.equal(payload.wins, 12);
});

test('buildMatchHistoryPayload clamps bounds and omits empty opponentId', () => {
  const payload = buildMatchHistoryPayload({
    userId: 'uid_1',
    opponentName: 'Royal Bot Expert',
    opponentId: '',
    mode: 'AI_EXPERT',
    result: 'WIN',
    endReason: 'CHECKMATE',
    playerScore: 999,
    opponentScore: -5,
    turns: 5000,
    durationSeconds: 1200,
    ratingDelta: 250,
  });
  assert.equal('opponentId' in payload, false);
  assert.equal(payload.playerScore, 200);
  assert.equal(payload.opponentScore, 0);
  assert.equal(payload.turns, 2000);
  assert.equal(payload.durationSeconds, 900);
  assert.equal(payload.ratingDelta, 100);
});

test('buildSettingsUpdatePayload allows only settings keys', () => {
  const updates = buildSettingsUpdatePayload({
    soundEnabled: false,
    boardTheme: 'CLASSIC_WALNUT',
    rating: 3999,
    email: 'spoof@example.com',
    wins: 999,
  });
  assert.deepEqual(updates, {
    soundEnabled: false,
    boardTheme: 'CLASSIC_WALNUT',
  });
});

test('computeSeasonPointsGain matches Android rules', () => {
  assert.equal(computeSeasonPointsGain('WIN', true, true), 30);
  assert.equal(computeSeasonPointsGain('WIN', false, true), 18);
  assert.equal(computeSeasonPointsGain('WIN', false, false), 8);
  assert.equal(computeSeasonPointsGain('DRAW', true, true), 5);
  assert.equal(computeSeasonPointsGain('LOSS', false, false), 2);
});

test('mapDocToLeaderboardEntry & mapDocToMatchHistory safely default missing fields', () => {
  const lb = mapDocToLeaderboardEntry('doc_1', { rating: 1400, wins: 7 });
  assert.equal(lb.userId, 'doc_1');
  assert.equal(lb.displayName, 'Royal Player');
  assert.equal(lb.photoUrl, null);
  assert.equal(lb.rating, 1400);

  const hist = mapDocToMatchHistory('m_1', 'uid_1', {
    opponentName: 'Rival',
    result: 'LOSS',
    endReason: 'RESIGN',
    playedAt: { toMillis: () => 1700000000000 },
  });
  assert.equal(hist.userId, 'uid_1');
  assert.equal(hist.result, 'LOSS');
  assert.equal(hist.playedAtMs, 1700000000000);
});
