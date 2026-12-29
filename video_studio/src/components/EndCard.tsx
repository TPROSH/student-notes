import React from 'react';
import { AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig } from 'remotion';

/**
 * Clean tactile paper-cutout end-card shown in the final 10 seconds.
 */
export const EndCard: React.FC<{ durationInFrames: number }> = ({ durationInFrames }) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  const enter = spring({
    frame,
    fps,
    config: { damping: 14, stiffness: 150, mass: 0.9 },
  });

  const exit = interpolate(
    frame,
    [durationInFrames - 18, durationInFrames],
    [1, 0],
    { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' }
  );

  const scale = interpolate(enter, [0, 1], [0.88, 1]) * interpolate(exit, [0, 1], [0.96, 1]);
  const opacity = Math.min(enter * 1.2, exit);

  return (
    <AbsoluteFill
      style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        backgroundColor: `rgba(18, 18, 22, ${opacity * 0.42})`,
        backdropFilter: 'blur(4px)',
        zIndex: 80,
        pointerEvents: 'none',
      }}
    >
      <div
        style={{
          position: 'relative',
          width: 780,
          padding: '44px 52px',
          backgroundColor: '#FAF6EE',
          borderRadius: 14,
          border: '2px solid rgba(24,24,27,0.16)',
          boxShadow: '0 28px 64px rgba(0,0,0,0.38), 0 8px 20px rgba(0,0,0,0.18)',
          backgroundImage: 'radial-gradient(rgba(24,24,27,0.05) 1px, transparent 0)',
          backgroundSize: '18px 18px',
          transform: `scale(${scale}) rotate(-0.8deg)`,
          opacity,
          fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
          textAlign: 'center',
        }}
      >
        {/* Masking tape strips */}
        <div
          style={{
            position: 'absolute',
            top: -14,
            left: '50%',
            transform: 'translateX(-50%) rotate(1.5deg)',
            width: 140,
            height: 28,
            backgroundColor: 'rgba(235, 224, 195, 0.85)',
            borderLeft: '2px dashed rgba(170, 155, 120, 0.4)',
            borderRight: '2px dashed rgba(170, 155, 120, 0.4)',
            boxShadow: '0 2px 6px rgba(0,0,0,0.1)',
          }}
        />

        <div
          style={{
            display: 'inline-block',
            padding: '6px 16px',
            borderRadius: 999,
            backgroundColor: '#16A34A',
            color: '#FFFFFF',
            fontSize: 15,
            fontWeight: 900,
            letterSpacing: '0.07em',
            textTransform: 'uppercase',
            marginBottom: 18,
          }}
        >
          Apache 2.0 — 100% Free & Open Source
        </div>

        <div
          style={{
            fontSize: 42,
            fontWeight: 900,
            color: '#18181B',
            letterSpacing: '-0.03em',
            lineHeight: 1.1,
          }}
        >
          github.com/TPROSH/student-notes
        </div>

        <div
          style={{
            marginTop: 14,
            fontSize: 22,
            fontWeight: 600,
            color: '#52525B',
          }}
        >
          Grab the prebuilt APK from Releases • Star the repo if it helps!
        </div>

        <div
          style={{
            marginTop: 28,
            display: 'inline-flex',
            alignItems: 'center',
            gap: 14,
            padding: '12px 26px',
            borderRadius: 12,
            backgroundColor: '#18181B',
            color: '#FAF6EE',
            fontSize: 22,
            fontWeight: 800,
            boxShadow: '0 10px 24px rgba(0,0,0,0.22)',
          }}
        >
          <span style={{ color: '#EF4444' }}>▶</span>
          <span>Subscribe</span>
          <span style={{ color: '#FDE047' }}>@roshf_tech</span>
        </div>
      </div>
    </AbsoluteFill>
  );
};
