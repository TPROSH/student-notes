import React from 'react';
import {
  AbsoluteFill,
  Audio,
  Easing,
  Sequence,
  Video,
  interpolate,
  spring,
  staticFile,
  useCurrentFrame,
  useVideoConfig,
} from 'remotion';
import { INTRO_DURATION_FRAMES } from '../directorCues';

/**
 * High-energy Gen-Z intro sequence (0.0s -> 4.5s, 135 frames at 30fps):
 *  - 0.0s–0.4s: Hard spring-physics scale-slam (1.18 -> 1.0) + tilt settle + whoosh/boom
 *  - 0.4s–3.8s: Full-energy GIF playback with subtle camera micro-push (1.0 -> 1.04) + sparkle
 *  - 3.8s–4.5s: Fast directional paper-tear wipe + exit whoosh into tablet walkthrough
 */
export const IntroSequence: React.FC = () => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();

  // 0.0s - 0.4s (frames 0..12): Hard spring scale-slam (never undershoot below 1.0 to avoid black borders)
  const slam = spring({
    frame,
    fps,
    config: { damping: 16, stiffness: 260, mass: 0.7 },
  });

  const slamScale = Math.max(1.02, interpolate(slam, [0, 1], [1.18, 1.02]));
  const slamTilt = interpolate(slam, [0, 1], [-1.6, 0]);

  // 0.4s - 3.8s (frames 12..114): Subtle camera micro-push
  const microPush = interpolate(frame, [12, 114], [1.02, 1.06], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.inOut(Easing.quad),
  });

  const combinedScale = frame < 12 ? slamScale : microPush;

  // 3.8s - 4.5s (frames 114..135): Fast directional paper-tear wipe
  const wipeProgress = interpolate(frame, [114, INTRO_DURATION_FRAMES], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.inOut(Easing.cubic),
  });

  // Wipe translates the entire intro card left-to-right off screen with a torn-paper leading edge
  const wipeX = interpolate(wipeProgress, [0, 1], [0, 1980]);

  // Light sparkle pop accent at ~1.0s
  const sparkleSpring = spring({
    frame: frame - 28,
    fps,
    config: { damping: 11, stiffness: 220 },
  });
  const sparkleFade = interpolate(frame, [52, 72], [1, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  // Build jagged torn-paper left edge for the wipe overlay
  const tornEdgePoints = [
    '60,0',
    '22,42',
    '54,96',
    '18,150',
    '48,214',
    '14,276',
    '52,338',
    '20,400',
    '46,462',
    '12,526',
    '50,590',
    '24,654',
    '48,718',
    '16,782',
    '54,846',
    '20,910',
    '44,974',
    '18,1030',
    '60,1080',
  ];

  return (
    <AbsoluteFill style={{ zIndex: 100, overflow: 'hidden', pointerEvents: 'none' }}>
      {/* Audio: Silent intro punchy whoosh + sub-boom slam (0.45 volume) */}
      <Sequence from={0} durationInFrames={40}>
        <Audio src={staticFile('sfx/whoosh.wav')} volume={0.45} />
      </Sequence>
      <Sequence from={0} durationInFrames={45}>
        <Audio src={staticFile('sfx/boom.wav')} volume={0.45} />
      </Sequence>

      {/* Light sparkle/pop accent mid-intro */}
      <Sequence from={28} durationInFrames={35}>
        <Audio src={staticFile('sfx/sparkle.wav')} volume={0.28} />
      </Sequence>
      <Sequence from={30} durationInFrames={20}>
        <Audio src={staticFile('sfx/pop.wav')} volume={0.22} />
      </Sequence>

      {/* Exit whoosh + paper rip for wipe transition */}
      <Sequence from={112} durationInFrames={28}>
        <Audio src={staticFile('sfx/whoosh.wav')} volume={0.45} />
      </Sequence>
      <Sequence from={114} durationInFrames={22}>
        <Audio src={staticFile('sfx/paper.wav')} volume={0.32} />
      </Sequence>

      {/* Sliding torn-paper intro container */}
      <div
        style={{
          position: 'absolute',
          inset: 0,
          transform: `translateX(${wipeX}px)`,
          filter: wipeProgress > 0.01 ? 'drop-shadow(-18px 0 32px rgba(0,0,0,0.45))' : 'none',
        }}
      >
        {/* Main full-screen animated GIF converted to smooth 1080p MP4 */}
        <AbsoluteFill style={{ backgroundColor: '#121216', overflow: 'hidden' }}>
          <div
            style={{
              width: '100%',
              height: '100%',
              transform: `scale(${combinedScale}) rotate(${slamTilt}deg)`,
              transformOrigin: 'center center',
            }}
          >
            <Video
              src={staticFile('intro_thumbnail.mp4')}
              muted
              style={{
                width: '100%',
                height: '100%',
                objectFit: 'cover',
              }}
            />
          </div>

          {/* Crisp corner sparkle accent */}
          {frame >= 28 && frame <= 74 && (
            <div
              style={{
                position: 'absolute',
                top: 90,
                right: 120,
                transform: `scale(${sparkleSpring * 1.15}) rotate(${frame * 1.8}deg)`,
                opacity: sparkleFade,
              }}
            >
              <svg width="78" height="78" viewBox="0 0 42 42">
                <path
                  d="M21 2 L24.5 16.5 L39 21 L24.5 25.5 L21 40 L17.5 25.5 L3 21 L17.5 16.5 Z"
                  fill="#FDE047"
                  stroke="#FAF6EE"
                  strokeWidth="2.5"
                />
              </svg>
            </div>
          )}
        </AbsoluteFill>

        {/* Tactile off-white torn-paper leading strip during wipe */}
        {wipeProgress > 0.005 && (
          <svg
            width="90"
            height="1080"
            viewBox="0 0 90 1080"
            style={{
              position: 'absolute',
              left: -58,
              top: 0,
              zIndex: 10,
            }}
          >
            <polygon
              points={`${tornEdgePoints.join(' ')} 90,1080 90,0`}
              fill="#FAF6EE"
            />
            <polyline
              points={tornEdgePoints.join(' ')}
              fill="none"
              stroke="rgba(24,24,27,0.16)"
              strokeWidth="2"
            />
          </svg>
        )}
      </div>
    </AbsoluteFill>
  );
};
