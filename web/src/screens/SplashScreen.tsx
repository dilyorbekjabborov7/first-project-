import React, { useEffect } from 'react';
import { RoyalEmblem } from '../components/RoyalComponents';

export function SplashScreen({ onFinished }: { onFinished: () => void }) {
  useEffect(() => {
    const t = window.setTimeout(onFinished, 950);
    return () => window.clearTimeout(t);
  }, [onFinished]);

  return (
    <div
      style={{
        minHeight: '100dvh',
        width: '100%',
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'center',
        justifyContent: 'center',
        padding: 32,
        textAlign: 'center',
      }}
    >
      <div style={{ animation: 'splash-in 520ms ease' }}>
        <RoyalEmblem size={172} />
      </div>
      <h1
        className="font-display"
        style={{
          margin: '26px 0 8px',
          fontSize: 34,
          letterSpacing: 3,
          color: 'var(--champagne)',
        }}
      >
        ROYALEMATE
      </h1>
      <p style={{ margin: 0, fontSize: 15, color: 'var(--silver)', letterSpacing: 0.5 }}>
        Think Strategically. Rule Royally.
      </p>
      <div className="spinner" style={{ marginTop: 34 }} />
    </div>
  );
}
