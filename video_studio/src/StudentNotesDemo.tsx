import React from 'react';
import {
  AbsoluteFill,
  Audio,
  Easing,
  Img,
  Sequence,
  Video,
  interpolate,
  staticFile,
  useCurrentFrame,
  useVideoConfig,
} from 'remotion';
import { ChapterCard, PaperCutout } from './components/PaperCutout';
import { PenAnnotation } from './components/AnimatedStylus';
import { DynamicCaptions, SegmentStamp } from './components/DynamicCaptions';
import { IntroSequence } from './components/IntroSequence';
import { EndCard } from './components/EndCard';
import {
  type ChapterCue,
  type CutoutCue,
  END_CARD_DURATION_SEC,
  END_CARD_START_RAW_SEC,
  INTRO_DURATION_FRAMES,
  INTRO_DURATION_SEC,
  type PenCue,
  type ZoomKeyframe,
} from './directorCues';

export type { ChapterCue, CutoutCue, PenCue, ZoomKeyframe };

export type StudentNotesDemoProps = {
  chapters: ChapterCue[];
  cutouts: CutoutCue[];
  penAnnotations: PenCue[];
  zooms: ZoomKeyframe[];
  segments: SegmentStamp[];
};

export const StudentNotesDemo: React.FC<StudentNotesDemoProps> = ({
  chapters,
  cutouts,
  penAnnotations,
  zooms,
  segments,
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  // Time relative to the start of the main tablet walkthrough (0 before intro ends)
  const rawSec = Math.max(0, (frame - INTRO_DURATION_FRAMES) / fps);

  // Smooth dynamic punch-in zooms toward active UI regions
  let camScale = 1;
  let camOriginX = 50;
  let camOriginY = 50;

  if (frame >= INTRO_DURATION_FRAMES) {
    for (const z of zooms) {
      if (rawSec >= z.startSec - 0.5 && rawSec <= z.endSec + 0.5) {
        const rampIn = interpolate(rawSec, [z.startSec - 0.45, z.startSec + 0.3], [0, 1], {
          extrapolateLeft: 'clamp',
          extrapolateRight: 'clamp',
          easing: Easing.out(Easing.cubic),
        });
        const rampOut = interpolate(rawSec, [z.endSec - 0.3, z.endSec + 0.5], [1, 0], {
          extrapolateLeft: 'clamp',
          extrapolateRight: 'clamp',
          easing: Easing.inOut(Easing.cubic),
        });
        const w = Math.min(rampIn, rampOut);
        camScale = 1 + (z.scale - 1) * w;
        camOriginX = 50 + (z.originX - 50) * w;
        camOriginY = 50 + (z.originY - 50) * w;
        break;
      }
    }
  }

  return (
    <AbsoluteFill
      style={{
        backgroundColor: '#F3EFE7',
        backgroundImage: 'radial-gradient(rgba(24,24,27,0.08) 1.5px, transparent 0)',
        backgroundSize: '28px 28px',
        overflow: 'hidden',
      }}
    >
      {/* Subtle warm desk vignette */}
      <AbsoluteFill
        style={{
          background:
            'radial-gradient(ellipse at center, rgba(255,255,255,0.28) 0%, rgba(220,213,198,0.45) 100%)',
          pointerEvents: 'none',
        }}
      />

      {/* Base tablet bezel always ready under the paper-tear wipe (shows frame 0 until INTRO_DURATION_FRAMES) */}
      <AbsoluteFill
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
        }}
      >
        <div
          style={{
            width: 1584,
            height: 998,
            borderRadius: 30,
            backgroundColor: '#18181B',
            padding: 16,
            boxShadow:
              '0 28px 64px rgba(24, 22, 18, 0.34), 0 8px 20px rgba(24, 22, 18, 0.16)',
            border: '1px solid rgba(255,255,255,0.08)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            transform: `scale(${camScale})`,
            transformOrigin: `${camOriginX}% ${camOriginY}%`,
          }}
        >
          <div
            style={{
              width: '100%',
              height: '100%',
              borderRadius: 18,
              overflow: 'hidden',
              backgroundColor: '#000',
              position: 'relative',
            }}
          >
            {frame < INTRO_DURATION_FRAMES ? (
              <Img
                src={staticFile('media/source_frame0.jpg')}
                style={{
                  width: '100%',
                  height: '100%',
                  objectFit: 'contain',
                }}
              />
            ) : (
              <Sequence from={INTRO_DURATION_FRAMES} layout="none">
                <Video
                  src={staticFile('media/source_proxy.mp4')}
                  muted
                  style={{
                    width: '100%',
                    height: '100%',
                    objectFit: 'contain',
                  }}
                />
              </Sequence>
            )}
          </div>
        </div>
      </AbsoluteFill>

      {/* Master normalized narration track (-14 LUFS lead track at 1.0 volume), shifted by INTRO_DURATION_FRAMES */}
      <Sequence from={INTRO_DURATION_FRAMES}>
        <Audio src={staticFile('media/narration_clean.m4a')} volume={1.0} />
      </Sequence>

      {/* Chapter title banners + subtle paper-rustle/whoosh SFX (tucked at 0.22-0.26) */}
      {chapters.map((ch) => {
        const from = INTRO_DURATION_FRAMES + Math.round(ch.startSec * fps);
        const dur = Math.max(24, Math.round(ch.durationSec * fps));
        return (
          <Sequence key={`ch-${ch.id ?? ch.index}`} from={from} durationInFrames={dur}>
            <ChapterCard
              index={ch.index}
              title={ch.title}
              subtitle={ch.subtitle}
              accentColor={ch.accentColor}
              durationInFrames={dur}
            />
            <Audio src={staticFile('sfx/paper.wav')} volume={0.26} />
            <Sequence from={2} durationInFrames={22}>
              <Audio src={staticFile('sfx/whoosh.wav')} volume={0.2} />
            </Sequence>
          </Sequence>
        );
      })}

      {/* Paper-cutout callout cards + synced tucked SFX (0.18-0.30) */}
      {cutouts.map((c, idx) => {
        const from = INTRO_DURATION_FRAMES + Math.round(c.startSec * fps);
        const dur = Math.max(30, Math.round(c.durationSec * fps));
        const sfxFile =
          c.sfx === 'sparkle'
            ? 'sfx/sparkle.wav'
            : c.sfx === 'pop'
            ? 'sfx/pop.wav'
            : c.sfx === 'whoosh'
            ? 'sfx/whoosh.wav'
            : c.sfx === 'click'
            ? 'sfx/click.wav'
            : 'sfx/paper.wav';
        return (
          <Sequence key={`cutout-${idx}-${c.startSec}`} from={from} durationInFrames={dur}>
            <PaperCutout
              title={c.title}
              subtitle={c.subtitle}
              tag={c.tag}
              accentColor={c.accentColor}
              paperColor={c.paperColor}
              x={c.x}
              y={c.y}
              width={c.width}
              rotate={c.rotate}
              durationInFrames={dur}
              sparkle={c.sparkle}
              stamp={c.stamp}
            />
            <Audio src={staticFile(sfxFile)} volume={c.stamp ? 0.32 : 0.24} />
            {c.stamp && (
              <Sequence from={0} durationInFrames={30}>
                <Audio src={staticFile('sfx/boom.wav')} volume={0.26} />
              </Sequence>
            )}
            {c.sparkle && (
              <Sequence from={8} durationInFrames={28}>
                <Audio src={staticFile('sfx/sparkle.wav')} volume={0.22} />
              </Sequence>
            )}
          </Sequence>
        );
      })}

      {/* Interactive animated stylus / pen annotations + soft pen SFX */}
      {penAnnotations.map((p, idx) => {
        const from = INTRO_DURATION_FRAMES + Math.round(p.startSec * fps);
        const dur = Math.max(24, Math.round(p.durationSec * fps));
        return (
          <Sequence key={`pen-${idx}-${p.startSec}`} from={from} durationInFrames={dur}>
            <PenAnnotation
              shape={p.shape}
              x1={p.x1}
              y1={p.y1}
              x2={p.x2}
              y2={p.y2}
              color={p.color}
              strokeWidth={p.strokeWidth}
              durationInFrames={dur}
              drawFrames={p.drawFrames}
            />
            <Audio src={staticFile('sfx/pen.wav')} volume={0.2} />
          </Sequence>
        );
      })}

      {/* Final 10-second end-card overlay */}
      <Sequence
        from={INTRO_DURATION_FRAMES + Math.round(END_CARD_START_RAW_SEC * fps)}
        durationInFrames={Math.round(END_CARD_DURATION_SEC * fps)}
      >
        <EndCard durationInFrames={Math.round(END_CARD_DURATION_SEC * fps)} />
        <Audio src={staticFile('sfx/sparkle.wav')} volume={0.26} />
      </Sequence>

      {/* Subtle corner watermark badge (hidden during intro) */}
      {frame >= INTRO_DURATION_FRAMES && (
        <div
          style={{
            position: 'absolute',
            right: 40,
            top: 28,
            padding: '7px 14px',
            borderRadius: 999,
            backgroundColor: 'rgba(250, 246, 238, 0.94)',
            border: '1px solid rgba(24,24,27,0.14)',
            boxShadow: '0 6px 16px rgba(0,0,0,0.12)',
            fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
            fontSize: 15,
            fontWeight: 800,
            color: '#18181B',
            letterSpacing: '0.02em',
            zIndex: 50,
            pointerEvents: 'none',
          }}
        >
          Student Notes <span style={{ color: '#2563EB' }}>v1.6.2</span>
        </div>
      )}

      {/* Bottom-center word-synced kinetic captions */}
      <DynamicCaptions segments={segments} timeOffsetSec={INTRO_DURATION_SEC} />

      {/* Opening animated GIF intro sequence (0.0s -> 4.5s) */}
      <Sequence from={0} durationInFrames={INTRO_DURATION_FRAMES}>
        <IntroSequence />
      </Sequence>
    </AbsoluteFill>
  );
};
