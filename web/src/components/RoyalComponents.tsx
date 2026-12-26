import React from 'react';
import { Droplets, Home, Gamepad2, Trophy, BarChart3, User } from 'lucide-react';
import { RoyalemateConfig } from '../game/models';

export type AppRoute =
  | 'HOME'
  | 'MODES'
  | 'RANKS'
  | 'TOURNAMENTS'
  | 'PROFILE'
  | 'MATCHMAKING'
  | 'GAMEPLAY'
  | 'HISTORY'
  | 'SETTINGS';

export function RoyalEmblem({ size = 140 }: { size?: number }) {
  return (
    <div className="royal-emblem" style={{ width: size, height: size }}>
      <img src="/assets/royalemate_emblem.jpg" alt="Royalemate emblem" />
    </div>
  );
}

export function RoyalCard({
  children,
  borderColor,
  style,
}: {
  children: React.ReactNode;
  borderColor?: string;
  style?: React.CSSProperties;
}) {
  return (
    <div
      className="royal-card"
      style={{
        ...(borderColor ? { borderColor } : null),
        ...style,
      }}
    >
      {children}
    </div>
  );
}

export function GoldButton({
  children,
  onClick,
  disabled,
  style,
  type = 'button',
}: {
  children: React.ReactNode;
  onClick?: () => void;
  disabled?: boolean;
  style?: React.CSSProperties;
  type?: 'button' | 'submit';
}) {
  return (
    <button
      type={type}
      className="gold-btn"
      onClick={onClick}
      disabled={disabled}
      style={style}
    >
      {children}
    </button>
  );
}

export function SectionHeader({ title, subtitle }: { title: string; subtitle?: string }) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 2 }}>
      <h2
        className="font-display"
        style={{ margin: 0, fontSize: 22, color: 'var(--champagne)', letterSpacing: 0.4 }}
      >
        {title}
      </h2>
      {subtitle && (
        <p style={{ margin: 0, fontSize: 13, color: 'var(--silver)' }}>{subtitle}</p>
      )}
    </div>
  );
}

export function LiquidityBar({
  amount,
  maxAmount = RoyalemateConfig.MAX_LIQUIDITY,
  compact = false,
}: {
  amount: number;
  maxAmount?: number;
  compact?: boolean;
}) {
  return (
    <div
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: compact ? 4 : 6,
        background: '#0A162E',
        border: '1px solid rgba(56, 189, 248, 0.48)',
        borderRadius: 20,
        padding: compact ? '4px 8px' : '6px 10px',
        flexShrink: 0,
      }}
    >
      <Droplets size={compact ? 14 : 17} color="#38BDF8" fill="#38BDF8" />
      <span
        style={{
          fontSize: compact ? 12 : 14,
          fontWeight: 700,
          color: 'var(--ivory)',
          fontVariantNumeric: 'tabular-nums',
        }}
      >
        {amount}/{maxAmount}
      </span>
      {!compact && (
        <div style={{ display: 'flex', gap: 3, marginLeft: 2 }}>
          {Array.from({ length: maxAmount }).map((_, i) => {
            const filled = i + 1 <= amount;
            return (
              <div
                key={i}
                style={{
                  width: 7,
                  height: 11,
                  borderRadius: 3,
                  background: filled
                    ? 'linear-gradient(180deg, #38BDF8, #0284C7)'
                    : '#1A2A48',
                  transition: 'background 200ms ease',
                }}
              />
            );
          })}
        </div>
      )}
    </div>
  );
}

const NAV_TABS: { route: AppRoute; label: string; Icon: typeof Home }[] = [
  { route: 'HOME', label: 'Home', Icon: Home },
  { route: 'MODES', label: 'Modes', Icon: Gamepad2 },
  { route: 'RANKS', label: 'Ranks', Icon: BarChart3 },
  { route: 'TOURNAMENTS', label: 'Cup', Icon: Trophy },
  { route: 'PROFILE', label: 'Profile', Icon: User },
];

export function BottomNav({
  currentRoute,
  onNavigate,
}: {
  currentRoute: AppRoute;
  onNavigate: (r: AppRoute) => void;
}) {
  return (
    <nav className="bottom-nav" aria-label="Main navigation">
      <div className="bottom-nav-inner">
        {NAV_TABS.map(({ route, label, Icon }) => {
          const active = currentRoute === route;
          return (
            <button
              key={route}
              type="button"
              className={`nav-item ${active ? 'active' : ''}`}
              onClick={() => onNavigate(route)}
            >
              <div className="nav-pill">
                <Icon size={20} strokeWidth={active ? 2.4 : 1.9} />
              </div>
              <span>{label}</span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}
