import React from 'react';
import { AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig } from 'remotion';

export type PaperCutoutProps = {
  title: string;
  subtitle?: string;
  tag?: string;
  accentColor?: string;
  x: number; // left px in 1920x1080
  y: number; // top px in 1920x1080
  width?: number;
  rotate?: number; // base degrees
  durationInFrames: number;
  sparkle?: boolean;
  icon?: string;
};

export const PaperCutout: React.FC<PaperCutoutProps> = ({
  title,
  subtitle,
  tag,
  accentColor = '#2563EB',
  x,
  y,
  width = 390,
  rotate = -2,
  durationInFrames,
  sparkle = false,
  icon,
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const enter = spring({
    frame,
    fps,
    config: { damping: 14, stiffness: 180, mass: 0.8 },
  });

  const exitFrames = 14;
  const exit = interpolate(
    frame,
    [durationInFrames - exitFrames, durationInFrames],
    [1, 0],
    { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' }
  );

  const scale = interpolate(enter, [0, 1], [0.78, 1]) * interpolate(exit, [0, 1], [0.92, 1]);
  const translateY = interpolate(enter, [0, 1], [28, 0]) + interpolate(exit, [0, 1], [-12, 0]);
  const wobble = Math.sin(frame / 18) * 0.65;
  const opacity = Math.min(enter * 1.3, exit);

  const sparklePop = sparkle
    ? spring({ frame: frame - 8, fps, config: { damping: 10, stiffness: 200 } })
    : 0;

  return (
    <div
      style={{
        position: 'absolute',
        left: x,
        top: y,
        width,
        transform: `translateY(${translateY}px) scale(${scale}) rotate(${rotate + wobble}deg)`,
        transformOrigin: 'center center',
        opacity,
        zIndex: 40,
        pointerEvents: 'none',
      }}
    >
      {/* Masking tape strip */}
      <div
        style={{
          position: 'absolute',
          top: -13,
          left: '50%',
          transform: 'translateX(-50%) rotate(-1.5deg)',
          width: 96,
          height: 24,
          backgroundColor: 'rgba(235, 224, 195, 0.78)',
          borderLeft: '2px dashed rgba(170, 155, 120, 0.35)',
          borderRight: '2px dashed rgba(170, 155, 120, 0.35)',
          boxShadow: '0 2px 4px rgba(0,0,0,0.08)',
          zIndex: 2,
        }}
      />

      {/* Torn/tactile paper card */}
      <div
        style={{
          position: 'relative',
          backgroundColor: '#FAF8F4',
          borderRadius: 10,
          padding: '22px 24px 20px 24px',
          border: '1.5px solid rgba(30, 30, 34, 0.14)',
          boxShadow:
            '0 18px 36px rgba(24, 22, 18, 0.22), 0 4px 10px rgba(24, 22, 18, 0.10)',
          fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
          backgroundImage:
            'radial-gradient(rgba(30,30,34,0.04) 1px, transparent 0)',
          backgroundSize: '18px 18px',
        }}
      >
        {tag && (
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '4px 10px',
              borderRadius: 999,
              backgroundColor: accentColor,
              color: '#FFFFFF',
              fontSize: 13,
              fontWeight: 800,
              letterSpacing: '0.06em',
              textTransform: 'uppercase',
              marginBottom: 10,
            }}
          >
            {icon && <span>{icon}</span>}
            <span>{tag}</span>
          </div>
        )}

        <div
          style={{
            fontSize: 28,
            fontWeight: 800,
            lineHeight: 1.15,
            color: '#18181B',
            letterSpacing: '-0.02em',
          }}
        >
          {title}
        </div>

        {subtitle && (
          <div
            style={{
              marginTop: 8,
              fontSize: 17,
              lineHeight: 1.38,
              fontWeight: 500,
              color: '#52525B',
            }}
          >
            {subtitle}
          </div>
        )}

        {/* Subtle hand-drawn accent underline */}
        <svg
          width="100%"
          height="10"
          viewBox="0 0 260 10"
          preserveAspectRatio="none"
          style={{ marginTop: 12, display: 'block' }}
        >
          <path
            d="M2 6 C 70 2, 160 9, 258 4"
            stroke={accentColor}
            strokeWidth="3.5"
            strokeLinecap="round"
            fill="none"
            opacity="0.85"
          />
        </svg>

        {sparkle && (
          <div
            style={{
              position: 'absolute',
              top: -16,
              right: -14,
              transform: `scale(${sparklePop}) rotate(${frame * 1.4}deg)`,
              opacity: sparklePop,
            }}
          >
            <svg width="42" height="42" viewBox="0 0 42 42">
              <path
                d="M21 2 L24.5 16.5 L39 21 L24.5 25.5 L21 40 L17.5 25.5 L3 21 L17.5 16.5 Z"
                fill="#F59E0B"
                stroke="#FAF8F4"
                strokeWidth="2.5"
              />
            </svg>
          </div>
        )}
      </div>
    </div>
  );
};

export const ChapterCard: React.FC<{
  index: string;
  title: string;
  subtitle: string;
  accentColor?: string;
  durationInFrames: number;
}> = ({ index, title, subtitle, accentColor = '#2563EB', durationInFrames }) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const enter = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 160 },
  });
  const exit = interpolate(
    frame,
    [durationInFrames - 16, durationInFrames],
    [1, 0],
    { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' }
  );
  const progress = Math.min(enter, exit);
  const tx = interpolate(enter, [0, 1], [-80, 0]) + interpolate(exit, [0, 1], [-30, 0]);

  return (
    <AbsoluteFill style={{ pointerEvents: 'none', zIndex: 55 }}>
      <div
        style={{
          position: 'absolute',
          left: 64,
          top: 52,
          transform: `translateX(${tx}px) rotate(-1deg)`,
          opacity: progress,
          display: 'flex',
          alignItems: 'center',
          gap: 18,
          backgroundColor: '#FAF8F4',
          padding: '16px 28px 16px 20px',
          borderRadius: 12,
          border: '1.5px solid rgba(24,24,27,0.14)',
          boxShadow: '0 16px 36px rgba(0,0,0,0.22)',
          fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
        }}
      >
        <div
          style={{
            width: 52,
            height: 52,
            borderRadius: 10,
            backgroundColor: accentColor,
            color: '#FFF',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            fontSize: 24,
            fontWeight: 900,
            letterSpacing: '-0.03em',
          }}
        >
          {index}
        </div>
        <div>
          <div style={{ fontSize: 27, fontWeight: 900, color: '#18181B', letterSpacing: '-0.02em' }}>
            {title}
          </div>
          <div style={{ fontSize: 16, fontWeight: 600, color: '#52525B', marginTop: 2 }}>
            {subtitle}
          </div>
        </div>
      </div>
    </AbsoluteFill>
  );
};
