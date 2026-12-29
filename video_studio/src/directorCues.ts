export const FPS = 30;
export const INTRO_DURATION_SEC = 4.5;
export const INTRO_DURATION_FRAMES = Math.round(INTRO_DURATION_SEC * FPS); // 135 frames
export const MAIN_DURATION_SEC = 587.23; // source.mp4 exact duration
export const TOTAL_DURATION_FRAMES = INTRO_DURATION_FRAMES + Math.ceil(MAIN_DURATION_SEC * FPS);

export type ChapterCue = {
  id?: string;
  index: string;
  title: string;
  subtitle: string;
  /** Raw timestamp in seconds from transcript.json (pre-intro offset) */
  startSec: number;
  durationSec: number;
  accentColor: string;
};

export type CutoutCue = {
  tag?: string;
  title: string;
  subtitle?: string;
  accentColor?: string;
  paperColor?: string;
  x: number;
  y: number;
  width?: number;
  rotate?: number;
  /** Raw timestamp in seconds from transcript.json (pre-intro offset) */
  startSec: number;
  durationSec: number;
  sparkle?: boolean;
  stamp?: boolean;
  sfx?: 'paper' | 'pop' | 'sparkle' | 'whoosh' | 'click';
};

export type AnnotationShape = 'underline' | 'circle' | 'arrow' | 'checkmark' | 'highlight';

export type PenCue = {
  shape: AnnotationShape;
  x1: number;
  y1: number;
  x2: number;
  y2: number;
  color?: string;
  strokeWidth?: number;
  /** Raw timestamp in seconds from transcript.json (pre-intro offset) */
  startSec: number;
  durationSec: number;
  drawFrames?: number;
};

export type ZoomKeyframe = {
  /** Raw timestamp in seconds from transcript.json (pre-intro offset) */
  startSec: number;
  endSec: number;
  scale: number;
  originX: number; // % 0..100
  originY: number; // % 0..100
};

/** Helper to format seconds as YouTube chapter timestamp M:SS or MM:SS */
export function formatChapterTime(sec: number): string {
  const s = Math.max(0, Math.floor(sec));
  const mins = Math.floor(s / 60);
  const rem = s % 60;
  return `${String(mins).padStart(2, '0')}:${String(rem).padStart(2, '0')}`;
}

export const CHAPTERS: ChapterCue[] = [
  {
    id: 'problem',
    index: '01',
    title: 'Why I Built Student Notes',
    subtitle: 'Free, offline-first alternative for Android tablets',
    startSec: 0.2,
    durationSec: 3.4,
    accentColor: '#2563EB',
  },
  {
    id: 'library',
    index: '02',
    title: 'Library Shelf & Templates',
    subtitle: 'Preloaded high-res templates + custom imports',
    startSec: 63.6,
    durationSec: 3.2,
    accentColor: '#0EA5E9',
  },
  {
    id: 'ui-tabs',
    index: '03',
    title: 'GoodNotes UI & Quick Tabs',
    subtitle: 'Light/Dark toggle + persistent open-notebook bar',
    startSec: 116.9,
    durationSec: 3.2,
    accentColor: '#6366F1',
  },
  {
    id: 'pens-sync',
    index: '04',
    title: '144Hz Pens & Drive Sync',
    subtitle: 'Jetpack Ink, laser pointer & Google Drive OAuth',
    startSec: 147.5,
    durationSec: 3.2,
    accentColor: '#10B981',
  },
  {
    id: 'ocr',
    index: '05',
    title: 'Offline Handwriting & Math OCR',
    subtitle: 'ML Kit Digital Ink + 20 offline fonts (zero API key)',
    startSec: 235.2,
    durationSec: 3.2,
    accentColor: '#F59E0B',
  },
  {
    id: 'krg',
    index: '06',
    title: 'PDF Knowledge Graph (KRG)',
    subtitle: 'Native Android 16 extraction & PageRank hubs',
    startSec: 297.5,
    durationSec: 3.4,
    accentColor: '#8B5CF6',
  },
  {
    id: 'tools',
    index: '07',
    title: 'Images, Highlighter & Taskbar',
    subtitle: 'Uniform blending, rotate bar & Zen auto-hide',
    startSec: 408.3,
    durationSec: 3.2,
    accentColor: '#EC4899',
  },
  {
    id: 'outro',
    index: '08',
    title: 'Calligraphy & Wrap-Up',
    subtitle: 'Tilt/pressure ribbon, scribble-to-erase & GitHub',
    startSec: 537.2,
    durationSec: 3.2,
    accentColor: '#EF4444',
  },
];

export const CUTOUTS: CutoutCue[] = [
  // HOOK / PROBLEM — Paid apps & modded APK limits
  {
    tag: 'The Problem',
    title: 'Paid Note Apps = Lock-In',
    subtitle: 'GoodNotes • Notability • Notewise • FreeNotes • Nebo • StarNotes',
    accentColor: '#EF4444',
    paperColor: '#FFF7F5',
    x: 56,
    y: 700,
    width: 440,
    rotate: -2.2,
    startSec: 25.0,
    durationSec: 6.2,
    sfx: 'paper',
  },
  {
    tag: 'Modded APK Catch',
    title: 'No Sync • No OCR • No AI',
    subtitle: 'Broken cloud backup, locked handwriting-to-text & math tools.',
    accentColor: '#F97316',
    paperColor: '#FFFBEB',
    x: 1410,
    y: 710,
    width: 440,
    rotate: 2.0,
    startSec: 43.0,
    durationSec: 7.5,
    sfx: 'pop',
  },
  // BIG STAMP SLAM: 100% FREE & OPEN SOURCE
  {
    tag: 'Apache 2.0 License',
    title: '100% FREE & OPEN SOURCE',
    subtitle: 'Student Notes v1.6.2 • Moto Pad 60 Pro (144Hz) + Moto Pen Pro',
    accentColor: '#16A34A',
    paperColor: '#F0FDF4',
    x: 1380,
    y: 120,
    width: 470,
    rotate: 2.4,
    startSec: 63.6,
    durationSec: 6.8,
    sparkle: true,
    stamp: true,
    sfx: 'sparkle',
  },
  // Templates
  {
    tag: 'Templates',
    title: '10 Bundled High-Res Pages',
    subtitle: 'Classic Ruled, Cornell, Weekly Planner & more — plus import your own.',
    accentColor: '#0EA5E9',
    x: 56,
    y: 710,
    width: 430,
    rotate: -2.0,
    startSec: 86.0,
    durationSec: 6.8,
    sfx: 'paper',
  },
  // Light / Dark Mode
  {
    tag: 'Theme Switch',
    title: 'Instant Light ↔ Dark Mode',
    subtitle: 'GoodNotes-style light shelf & calm dark study mode in one tap.',
    accentColor: '#6366F1',
    x: 1435,
    y: 710,
    width: 420,
    rotate: 1.8,
    startSec: 112.0,
    durationSec: 6.2,
    sfx: 'pop',
  },
  // Quick-Tab Bar
  {
    tag: 'Fast Switching',
    title: 'Open-Notebooks Quick-Tab Bar',
    subtitle: 'Jump seamlessly between notes & PDFs across Library, Canvas & Pages.',
    accentColor: '#6366F1',
    x: 56,
    y: 230,
    width: 420,
    rotate: -1.8,
    startSec: 128.0,
    durationSec: 6.2,
    sfx: 'paper',
  },
  // 3 Pen Slots + Laser
  {
    tag: '144Hz Ink Engine',
    title: '3 Pen Slots + Laser Pointer',
    subtitle: 'Jetpack Ink 1.0.0 with motion prediction & palm rejection.',
    accentColor: '#10B981',
    x: 1435,
    y: 195,
    width: 420,
    rotate: 2.1,
    startSec: 190.0,
    durationSec: 6.0,
    sparkle: true,
    sfx: 'pop',
  },
  // Google Drive Sync
  {
    tag: 'Cloud Backup',
    title: 'Google Drive OAuth Sync',
    subtitle: 'Single-folder drive.file scope — zero hardcoded API keys.',
    accentColor: '#10B981',
    x: 56,
    y: 690,
    width: 430,
    rotate: -1.6,
    startSec: 205.0,
    durationSec: 7.5,
    sfx: 'paper',
  },
  // Offline Handwriting OCR
  {
    tag: '100% Offline OCR',
    title: 'Ink → Text & Math (20 Fonts)',
    subtitle: 'On-device ML Kit Digital Ink 19.0.0 — zero API fees.',
    accentColor: '#F59E0B',
    paperColor: '#FFFBEB',
    x: 1430,
    y: 165,
    width: 430,
    rotate: 1.7,
    startSec: 238.0,
    durationSec: 6.8,
    sparkle: true,
    sfx: 'sparkle',
  },
  // Formula Box
  {
    tag: 'Formula Mode',
    title: 'Math & Equation Boxing',
    subtitle: 'Recognizes equations cleanly and frames them on the page.',
    accentColor: '#F59E0B',
    x: 56,
    y: 720,
    width: 410,
    rotate: -2.1,
    startSec: 266.0,
    durationSec: 6.2,
    sfx: 'paper',
  },
  // KRG Hero Feature
  {
    tag: 'Hero Feature',
    title: 'Knowledge Representation Graph',
    subtitle: 'Android 16 PdfRenderer extraction → PageRank hubs & concept clusters.',
    accentColor: '#8B5CF6',
    paperColor: '#F5F3FF',
    x: 56,
    y: 160,
    width: 445,
    rotate: -1.9,
    startSec: 360.0,
    durationSec: 8.0,
    sparkle: true,
    sfx: 'sparkle',
  },
  // Tap node -> open page
  {
    tag: 'Instant Jump',
    title: 'Tap Any Node → Open Page',
    subtitle: 'Jumps directly to the exact PDF page where a concept is taught.',
    accentColor: '#8B5CF6',
    x: 1430,
    y: 690,
    width: 420,
    rotate: 2.0,
    startSec: 392.0,
    durationSec: 6.5,
    sfx: 'pop',
  },
  // Uniform Highlighter
  {
    tag: 'Fixed Blending',
    title: 'Uniform Highlighter Ink',
    subtitle: 'Overlapping strokes merge smoothly with zero ugly dark banding.',
    accentColor: '#EC4899',
    x: 1430,
    y: 220,
    width: 420,
    rotate: 1.7,
    startSec: 454.0,
    durationSec: 6.5,
    sfx: 'paper',
  },
  // Movable / Rotatable Taskbar
  {
    tag: 'Ergonomics',
    title: 'Movable & Rotatable Taskbar',
    subtitle: 'Dock horizontal/vertical, drag anywhere, or enable Zen auto-hide.',
    accentColor: '#EC4899',
    x: 56,
    y: 230,
    width: 420,
    rotate: -1.8,
    startSec: 482.0,
    durationSec: 6.8,
    sfx: 'whoosh',
  },
  // Calligraphy & Hardened v1.6.2
  {
    tag: 'v1.6.2 Hardened',
    title: 'Calligraphy & Scribble-to-Erase',
    subtitle: 'One-Euro filter, bounded caches & zero crash assertions.',
    accentColor: '#EF4444',
    x: 1430,
    y: 190,
    width: 430,
    rotate: 2.0,
    startSec: 540.0,
    durationSec: 7.5,
    sparkle: true,
    sfx: 'sparkle',
  },
];

export const PEN_ANNOTATIONS: PenCue[] = [
  // Checkmark next to "100% Free & Open Source" stamp
  {
    shape: 'checkmark',
    x1: 1320,
    y1: 175,
    x2: 1365,
    y2: 215,
    color: '#16A34A',
    strokeWidth: 7,
    startSec: 64.4,
    durationSec: 4.5,
    drawFrames: 16,
  },
  // Circle theme toggle & sync pills
  {
    shape: 'circle',
    x1: 990,
    y1: 125,
    x2: 1120,
    y2: 195,
    color: '#10B981',
    strokeWidth: 5,
    startSec: 113.0,
    durationSec: 3.8,
    drawFrames: 24,
  },
  // Underline Open-Notebooks quick-tab bar at top-left
  {
    shape: 'underline',
    x1: 210,
    y1: 128,
    x2: 520,
    y2: 128,
    color: '#6366F1',
    strokeWidth: 6,
    startSec: 129.2,
    durationSec: 4.0,
    drawFrames: 22,
  },
  // Arrow pointing to Study Insights PageRank panel in KRG
  {
    shape: 'arrow',
    x1: 1345,
    y1: 310,
    x2: 1495,
    y2: 360,
    color: '#F59E0B',
    strokeWidth: 6,
    startSec: 369.0,
    durationSec: 4.5,
    drawFrames: 22,
  },
  // Circle bottom-right "Open Page" button
  {
    shape: 'circle',
    x1: 1340,
    y1: 865,
    x2: 1515,
    y2: 940,
    color: '#8B5CF6',
    strokeWidth: 6,
    startSec: 396.5,
    durationSec: 3.5,
    drawFrames: 20,
  },
  // Arrow pointing to taskbar rotate / drag handle
  {
    shape: 'arrow',
    x1: 1280,
    y1: 240,
    x2: 1365,
    y2: 185,
    color: '#EC4899',
    strokeWidth: 6,
    startSec: 484.0,
    durationSec: 4.0,
    drawFrames: 22,
  },
];

export const ZOOMS: ZoomKeyframe[] = [
  // Library & template picker punch-in
  { startSec: 86.0, endSec: 94.5, scale: 1.14, originX: 50, originY: 46 },
  // Quick-tab bar punch-in
  { startSec: 128.5, endSec: 135.5, scale: 1.13, originX: 36, originY: 16 },
  // Pen / ink toolbar & laser pointer
  { startSec: 150.0, endSec: 158.0, scale: 1.14, originX: 52, originY: 22 },
  // Google Drive sync punch-in
  { startSec: 205.5, endSec: 213.0, scale: 1.12, originX: 68, originY: 18 },
  // Offline OCR font selector / color picker punch-in
  { startSec: 238.0, endSec: 252.5, scale: 1.16, originX: 50, originY: 44 },
  // PDF import / KRG node cluster punch-in
  { startSec: 366.0, endSec: 382.5, scale: 1.17, originX: 58, originY: 42 },
  // Uniform highlighter stroke comparison
  { startSec: 462.0, endSec: 472.0, scale: 1.15, originX: 46, originY: 38 },
];

/** Final 10 seconds end-card overlay (in raw source seconds) */
export const END_CARD_DURATION_SEC = 10.0;
export const END_CARD_START_RAW_SEC = MAIN_DURATION_SEC - END_CARD_DURATION_SEC;
