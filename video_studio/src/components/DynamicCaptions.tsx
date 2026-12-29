import React from 'react';
import { useCurrentFrame, useVideoConfig } from 'remotion';

export type WordStamp = {
  word: string;
  start: number;
  end: number;
};

export type SegmentStamp = {
  id: number;
  start: number;
  end: number;
  text: string;
  words: WordStamp[];
};

/**
 * Clean, high-contrast bottom-center dynamic captions synced to Whisper word
 * timestamps. Positioned centered and compact so it avoids the tablet's
 * bottom-left zoom/page pill.
 */
export const DynamicCaptions: React.FC<{ segments: SegmentStamp[] }> = ({ segments }) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const now = frame / fps;

  const active = segments.find((s) => now >= s.start - 0.08 && now <= s.end + 0.12);
  if (!active) return null;

  const words = active.words && active.words.length > 0 ? active.words : [];

  // Show a readable sliding window of ~8 words so captions stay single-line and crisp
  let displayWords = words;
  if (words.length > 9) {
    let currentIdx = words.findIndex((w) => now >= w.start && now <= w.end);
    if (currentIdx === -1) {
      currentIdx = words.findIndex((w) => w.start > now);
      if (currentIdx === -1) currentIdx = words.length - 1;
    }
    const pageStart = Math.floor(currentIdx / 8) * 8;
    displayWords = words.slice(pageStart, pageStart + 8);
  }

  return (
    <div
      style={{
        position: 'absolute',
        bottom: 30,
        left: '50%',
        transform: 'translateX(-50%)',
        maxWidth: 1120,
        padding: '10px 22px',
        borderRadius: 14,
        backgroundColor: 'rgba(18, 18, 22, 0.86)',
        border: '1px solid rgba(255,255,255,0.14)',
        boxShadow: '0 10px 28px rgba(0,0,0,0.32)',
        backdropFilter: 'blur(8px)',
        fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
        fontSize: 28,
        fontWeight: 700,
        lineHeight: 1.25,
        textAlign: 'center',
        color: '#F4F4F5',
        zIndex: 60,
        pointerEvents: 'none',
        whiteSpace: 'normal',
      }}
    >
      {displayWords.length > 0 ? (
        displayWords.map((w, idx) => {
          const isCurrent = now >= w.start - 0.04 && now <= w.end + 0.08;
          return (
            <span
              key={`${active.id}-${idx}-${w.start}`}
              style={{
                color: isCurrent ? '#FDE047' : '#F4F4F5',
                textShadow: isCurrent ? '0 0 12px rgba(253, 224, 71, 0.35)' : 'none',
                transition: 'color 80ms linear',
              }}
            >
              {w.word}
            </span>
          );
        })
      ) : (
        <span>{active.text}</span>
      )}
    </div>
  );
};
