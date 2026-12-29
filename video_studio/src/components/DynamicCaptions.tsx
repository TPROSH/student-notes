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

/** Context-aware Whisper transcription cleanup for proper nouns & technical terms */
const PHRASE_REPLACEMENTS: [RegExp, string][] = [
  [/\bno twice\b/gi, 'Notewise'],
  [/\bnote why\b/gi, 'Notewise'],
  [/\bgood notes\b/gi, 'GoodNotes'],
  [/\bgood note\b/gi, 'GoodNotes'],
  [/\bstudent notes\b/gi, 'Student Notes'],
  [/\bnotability\b/gi, 'Notability'],
  [/\bfreenotes\b/gi, 'FreeNotes'],
  [/\bstarnotes\b/gi, 'StarNotes'],
  [/\bknowledge representation graph\b/gi, 'Knowledge Representation Graph'],
  [/\bgoogle drive\b/gi, 'Google Drive'],
  [/\bgoogle's oath api\b/gi, "Google's OAuth API"],
  [/\boath api\b/gi, 'OAuth API'],
  [/\bsings it\b/gi, 'syncs it'],
  [/\braw chef underscore tech\b/gi, '@roshf_tech'],
  [/\brosh f-tech\b/gi, '@roshf_tech'],
  [/\btp rosh\b/gi, 'TPROSH'],
  [/\bdot json\b/gi, '.json'],
  [/\borc math\b/gi, 'OCR Math'],
  [/\bscrabble to remove\b/gi, 'scribble to remove'],
  [/\bmaths to text\b/gi, 'Math to Text'],
  [/\ba razor\b/gi, 'an eraser'],
  [/\bblog thing\b/gi, 'box thing'],
  [/\bline dark mode\b/gi, 'light/dark mode'],
  [/\bmoto pad 60 pro\b/gi, 'Moto Pad 60 Pro'],
  [/\bmoto pen pro\b/gi, 'Moto Pen Pro'],
  [/\bapache 2\.0\b/gi, 'Apache 2.0'],
  [/\bgithub\b/gi, 'GitHub'],
];

const WORD_REPLACEMENTS: Record<string, string> = {
  russian: 'Roshan',
  rosh: 'Rosh',
  github: 'GitHub',
  nebo: 'Nebo',
  notewise: 'Notewise',
  goodnotes: 'GoodNotes',
  freenotes: 'FreeNotes',
  starnotes: 'StarNotes',
  notability: 'Notability',
  oath: 'OAuth',
  sings: 'syncs',
  scrabble: 'scribble',
  orc: 'OCR',
};

function cleanPhrase(text: string): string {
  let out = text;
  for (const [regex, repl] of PHRASE_REPLACEMENTS) {
    out = out.replace(regex, repl);
  }
  out = out.replace(/\bRussian\b/g, 'Roshan');
  return out;
}

function cleanWord(raw: string): string {
  const lead = raw.match(/^\s*/)?.[0] ?? '';
  const trimmed = raw.trim();
  const match = trimmed.match(/^([^a-zA-Z0-9@]*)([a-zA-Z0-9@._-]+)([^a-zA-Z0-9@]*)$/);
  if (!match) return raw;
  const [, pre, core, post] = match;
  const lower = core.toLowerCase();
  if (WORD_REPLACEMENTS[lower]) {
    return `${lead}${pre}${WORD_REPLACEMENTS[lower]}${post}`;
  }
  return raw;
}

/**
 * Clean, high-contrast bottom-center kinetic captions synced to Whisper word
 * timestamps with automatic typo correction. Expects `timeOffsetSec` matching
 * the intro GIF duration so words align 1:1 with the shifted narration track.
 */
export const DynamicCaptions: React.FC<{
  segments: SegmentStamp[];
  timeOffsetSec?: number;
}> = ({ segments, timeOffsetSec = 0 }) => {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const now = frame / fps - timeOffsetSec;

  if (now < 0) return null;

  const active = segments.find((s) => now >= s.start - 0.08 && now <= s.end + 0.12);
  if (!active) return null;

  const words = active.words && active.words.length > 0 ? active.words : [];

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
        bottom: 28,
        left: '50%',
        transform: 'translateX(-50%)',
        maxWidth: 1140,
        padding: '10px 24px',
        borderRadius: 14,
        backgroundColor: 'rgba(18, 18, 22, 0.88)',
        border: '1.5px solid rgba(250, 246, 238, 0.18)',
        boxShadow: '0 10px 28px rgba(0,0,0,0.34)',
        backdropFilter: 'blur(8px)',
        fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
        fontSize: 28,
        fontWeight: 750,
        lineHeight: 1.25,
        textAlign: 'center',
        color: '#FAF6EE',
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
                color: isCurrent ? '#FDE047' : '#FAF6EE',
                textShadow: isCurrent ? '0 0 12px rgba(253, 224, 71, 0.4)' : 'none',
                transition: 'color 70ms linear',
              }}
            >
              {cleanWord(w.word)}
            </span>
          );
        })
      ) : (
        <span>{cleanPhrase(active.text)}</span>
      )}
    </div>
  );
};
