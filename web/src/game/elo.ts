export function calculateEloDelta(
  playerRating: number,
  opponentRating: number,
  resultScore: number, // 1.0 = win, 0.5 = draw, 0.0 = loss
  kFactor = 32
): number {
  const expected = 1.0 / (1.0 + Math.pow(10, (opponentRating - playerRating) / 400.0));
  const raw = Math.round(kFactor * (resultScore - expected));
  return Math.max(-50, Math.min(50, raw));
}
