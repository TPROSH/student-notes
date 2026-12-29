import React from 'react';
import { AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig } from 'remotion';

export type PaperCutoutProps = {
  title: string;
  subtitle?: string;
  tag?: string;
  accentColor?: string;
  paperColor?: string;
  x: number; // left px in 1920x1080
  y: number; // top px in 1920x1080
  width?: number;
  rotate?: number; // base degrees
  durationInFrames: number;
  sparkle?: boolean;
  stamp?: boolean;
  icon?: string;
};

/** Subtle torn-paper polygon clip-path for tactile cutout edges */
const TORN_CARD_CLIP =
  'polygon(0% 1.8%, 4% 0%, 10% 1.2%, 18% 0.2%, 27% 1.4%, 36% 0%, 46% 1.1%, 57% 0.3%, 68% 1.5%, 79% 0%, 89% 1.2%, 96% 0.2%, 100% 2%, 99.3% 18%, 100% 35%, 99.2% 54%, 100% 72%, 99.4% 89%, 100% 98.2%, 94% 100%, 85% 98.6%, 74% 99.8%, 63% 98.4%, 52% 100%, 41% 98.7%, 30% 99.8%, 19% 98.5%, 9% 100%, 0% 98.3%, 0.6% 80%, 0% 62%, 0.7% 44%, 0% 26%)';

export const PaperCutout: React.FC<PaperCutoutProps> = ({
  title,
  subtitle,
  tag,
  accentColor = '#2563EB',
  paperColor = '#FAF6EE',
  x,
  y,
  width = 410,
  rotate = -2,
  durationInFrames,
  sparkle = false,
  stamp = false,
  icon,
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const enter = spring({
    frame,
    fps,
    config: stamp
      ? { damping: 10, stiffness: 280, mass: 0.65 }
      : { damping: 14, stiffness: 190, mass: 0.8 },
  });

  const exitFrames = 14;
  const exit = interpolate(
    frame,
    [durationInFrames - exitFrames, durationInFrames],
    [1, 0],
    { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' }
  );

  const scale = stamp
    ? interpolate(enter, [0, 1], [1.45, 1]) * interpolate(exit, [0, 1], [0.92, 1])
    : interpolate(enter, [0, 1], [0.76, 1]) * interpolate(exit, [0, 1], [0.92, 1]);

  const translateY = stamp
    ? interpolate(exit, [0, 1], [-10, 0])
    : interpolate(enter, [0, 1], [28, 0]) + interpolate(exit, [0, 1], [-12, 0]);
  const wobble = Math.sin(frame / 18) * 0.55;
  const opacity = Math.min(enter * 1.4, exit);

  const sparklePop = sparkle
    ? spring({ frame: frame - 8, fps, config: { damping: 10, stiffness: 210 } })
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
        filter: 'drop-shadow(0 16px 28px rgba(24, 22, 18, 0.24))',
      }}
    >
      {/* Masking tape strip */}
      <div
        style={{
          position: 'absolute',
          top: -12,
          left: '50%',
          transform: 'translateX(-50%) rotate(-1.5deg)',
          width: 98,
          height: 24,
          backgroundColor: 'rgba(235, 224, 195, 0.82)',
          borderLeft: '2px dashed rgba(170, 155, 120, 0.4)',
          borderRight: '2px dashed rgba(170, 155, 120, 0.4)',
          boxShadow: '0 2px 4px rgba(0,0,0,0.08)',
          zIndex: 2,
        }}
      />

      {/* Torn craft-paper card */}
      <div
        style={{
          position: 'relative',
          backgroundColor: paperColor,
          clipPath: TORN_CARD_CLIP,
          padding: '24px 26px 22px 26px',
          border: stamp ? `3px solid ${accentColor}` : '1.5px solid rgba(30, 30, 34, 0.14)',
          fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
          backgroundImage: 'radial-gradient(rgba(30,30,34,0.045) 1px, transparent 0)',
          backgroundSize: '16px 16px',
        }}
      >
        {tag && (
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '4px 11px',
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
            fontSize: stamp ? 31 : 27,
            fontWeight: 900,
            lineHeight: 1.14,
            color: stamp ? accentColor : '#18181B',
            letterSpacing: '-0.025em',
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

        {/* Hand-drawn accent underline */}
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
            opacity="0.88"
          />
        </svg>
      </div>

      {sparkle && (
        <div
          style={{
            position: 'absolute',
            top: -16,
            right: -14,
            transform: `scale(${sparklePop}) rotate(${frame * 1.6}deg)`,
            opacity: sparklePop,
            zIndex: 5,
          }}
        >
          <svg width="44" height="44" viewBox="0 0 42 42">
            <path
              d="M21 2 L24.5 16.5 L39 21 L24.5 25.5 L21 40 L17.5 25.5 L3 21 L17.5 16.5 Z"
              fill="#F59E0B"
              stroke="#FAF6EE"
              strokeWidth="2.5"
            />
          </svg>
        </div>
      )}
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
    config: { damping: 14, stiffness: 220, mass: 0.7 },
  });
  const exit = interpolate(
    frame,
    [durationInFrames - 12, durationInFrames],
    [1, 0],
    { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' }
  );
  const progress = Math.min(enter, exit);
  const tx = interpolate(enter, [0, 1], [-100, 0]) + interpolate(exit, [0, 1], [-40, 0]);

  return (
    <AbsoluteFill style={{ pointerEvents: 'none', zIndex: 55 }}>
      <div
        style={{
          position: 'absolute',
          left: 52,
          top: 38,
          transform: `translateX(${tx}px) rotate(-1.2deg)`,
          opacity: progress,
          filter: 'drop-shadow(0 14px 28px rgba(0,0,0,0.22))',
        }}
      >
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: 16,
            backgroundColor: '#FAF6EE',
            clipPath: TORN_CARD_CLIP,
            padding: '14px 28px 14px 18px',
            fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
            backgroundImage: 'radial-gradient(rgba(30,30,34,0.04) 1px, transparent 0)',
            backgroundSize: '14px 14px',
          }}
        >
          <div
            style={{
              width: 48,
              height: 48,
              borderRadius: 10,
              backgroundColor: accentColor,
              color: '#FFF',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              fontSize: 22,
              fontWeight: 900,
              letterSpacing: '-0.03em',
            }}
          >
            {index}
          </div>
          <div>
            <div style={{ fontSize: 25, fontWeight: 900, color: '#18181B', letterSpacing: '-0.02em' }}>
              {title}
            </div>
            <div style={{ fontSize: 15, fontWeight: 600, color: '#52525B', marginTop: 1 }}>
              {subtitle}
            </div>
          </div>
        </div>
      </div>
    </AbsoluteFill>
  );
};
