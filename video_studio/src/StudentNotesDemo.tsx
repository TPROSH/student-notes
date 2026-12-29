import React from 'react';
import {
  AbsoluteFill,
  Audio,
  Easing,
  Sequence,
  Video,
  interpolate,
  staticFile,
  useCurrentFrame,
  useVideoConfig,
} from 'remotion';
import { ChapterCard, PaperCutout } from './components/PaperCutout';
import { AnnotationShape, PenAnnotation } from './components/AnimatedStylus';
import { DynamicCaptions, SegmentStamp } from './components/DynamicCaptions';

export type ChapterCue = {
  index: string;
  title: string;
  subtitle: string;
  startSec: number;
  durationSec: number;
  accentColor?: string;
};

export type CutoutCue = {
  title: string;
  subtitle?: string;
  tag?: string;
  icon?: string;
  accentColor?: string;
  x: number;
  y: number;
  width?: number;
  rotate?: number;
  startSec: number;
  durationSec: number;
  sparkle?: boolean;
  sfx?: 'paper' | 'pop' | 'sparkle' | 'whoosh';
};

export type PenCue = {
  shape: AnnotationShape;
  x1: number;
  y1: number;
  x2: number;
  y2: number;
  color?: string;
  strokeWidth?: number;
  startSec: number;
  durationSec: number;
  drawFrames?: number;
};

export type ZoomKeyframe = {
  startSec: number;
  endSec: number;
  scale: number;
  originX: number; // % 0..100
  originY: number; // % 0..100
};

export type StudentNotesDemoProps = {
  chapters: ChapterCue[];
  cutouts: CutoutCue[];
  penAnnotations: PenCue[];
  zooms: ZoomKeyframe[];
  segments: SegmentStamp[];
  audioOffsetFrames?: number;
};

export const StudentNotesDemo: React.FC<StudentNotesDemoProps> = ({
  chapters,
  cutouts,
  penAnnotations,
  zooms,
  segments,
  audioOffsetFrames = 0,
}) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const nowSec = frame / fps;

  // Smooth spring-like zoom/pan when highlighting specific UI regions
  let camScale = 1;
  let camOriginX = 50;
  let camOriginY = 50;

  for (const z of zooms) {
    if (nowSec >= z.startSec - 0.5 && nowSec <= z.endSec + 0.5) {
      const rampIn = interpolate(nowSec, [z.startSec - 0.45, z.startSec + 0.25], [0, 1], {
        extrapolateLeft: 'clamp',
        extrapolateRight: 'clamp',
        easing: Easing.out(Easing.cubic),
      });
      const rampOut = interpolate(nowSec, [z.endSec - 0.25, z.endSec + 0.45], [1, 0], {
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

      {/* Base tablet bezel holding the 2944x1840 (16:10) screen recording */}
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
            <Video
              src={staticFile('media/source.mp4')}
              muted
              style={{
                width: '100%',
                height: '100%',
                objectFit: 'contain',
              }}
            />
          </div>
        </div>
      </AbsoluteFill>

      {/* Master normalized narration track (-14 LUFS) */}
      <Sequence from={audioOffsetFrames}>
        <Audio src={staticFile('media/narration_clean.m4a')} volume={1} />
      </Sequence>

      {/* Chapter title cards + boom/whoosh SFX */}
      {chapters.map((ch) => {
        const from = Math.max(0, Math.round(ch.startSec * fps));
        const dur = Math.max(30, Math.round(ch.durationSec * fps));
        return (
          <Sequence key={`ch-${ch.index}-${ch.startSec}`} from={from} durationInFrames={dur}>
            <ChapterCard
              index={ch.index}
              title={ch.title}
              subtitle={ch.subtitle}
              accentColor={ch.accentColor}
              durationInFrames={dur}
            />
            <Audio src={staticFile('sfx/boom.wav')} volume={0.35} />
            <Sequence from={4} durationInFrames={25}>
              <Audio src={staticFile('sfx/whoosh.wav')} volume={0.28} />
            </Sequence>
          </Sequence>
        );
      })}

      {/* Paper-cutout callout cards + synced SFX */}
      {cutouts.map((c, idx) => {
        const from = Math.max(0, Math.round(c.startSec * fps));
        const dur = Math.max(30, Math.round(c.durationSec * fps));
        const sfxFile =
          c.sfx === 'sparkle'
            ? 'sfx/sparkle.wav'
            : c.sfx === 'pop'
            ? 'sfx/pop.wav'
            : c.sfx === 'whoosh'
            ? 'sfx/whoosh.wav'
            : 'sfx/paper.wav';
        return (
          <Sequence key={`cutout-${idx}-${c.startSec}`} from={from} durationInFrames={dur}>
            <PaperCutout
              title={c.title}
              subtitle={c.subtitle}
              tag={c.tag}
              icon={c.icon}
              accentColor={c.accentColor}
              x={c.x}
              y={c.y}
              width={c.width}
              rotate={c.rotate}
              durationInFrames={dur}
              sparkle={c.sparkle}
            />
            <Audio src={staticFile(sfxFile)} volume={c.sfx === 'sparkle' ? 0.34 : 0.38} />
            {c.sparkle && (
              <Sequence from={8} durationInFrames={30}>
                <Audio src={staticFile('sfx/sparkle.wav')} volume={0.28} />
              </Sequence>
            )}
          </Sequence>
        );
      })}

      {/* Interactive animated stylus / pen annotations + pen SFX */}
      {penAnnotations.map((p, idx) => {
        const from = Math.max(0, Math.round(p.startSec * fps));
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
            <Audio src={staticFile('sfx/pen.wav')} volume={0.32} />
          </Sequence>
        );
      })}

      {/* Subtle corner watermark badge */}
      <div
        style={{
          position: 'absolute',
          right: 40,
          top: 30,
          padding: '7px 14px',
          borderRadius: 999,
          backgroundColor: 'rgba(250, 248, 244, 0.92)',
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

      {/* Bottom-center word-synced dynamic captions */}
      <DynamicCaptions segments={segments} />
    </AbsoluteFill>
  );
};
