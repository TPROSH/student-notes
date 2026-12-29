import React from 'react';
import { Easing, interpolate, useCurrentFrame } from 'remotion';
import type { AnnotationShape } from '../directorCues';

export type PenAnnotationProps = {
  shape: AnnotationShape;
  x1: number;
  y1: number;
  x2: number;
  y2: number;
  color?: string;
  strokeWidth?: number;
  durationInFrames: number;
  drawFrames?: number;
};

/**
 * Animated SVG stylus/pen (Moto Pen Pro style) that glides across the frame
 * to draw crisp hand-drawn marker underlines, circles, arrows, checkmarks,
 * or highlighter bars pointing at UI elements.
 */
export const PenAnnotation: React.FC<PenAnnotationProps> = ({
  shape,
  x1,
  y1,
  x2,
  y2,
  color = '#EF4444',
  strokeWidth = 6,
  durationInFrames,
  drawFrames = 24,
}) => {
  const frame = useCurrentFrame();

  const drawProgress = interpolate(frame, [0, drawFrames], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
    easing: Easing.out(Easing.cubic),
  });

  const fadeOut = interpolate(
    frame,
    [durationInFrames - 12, durationInFrames],
    [1, 0],
    { extrapolateLeft: 'clamp', extrapolateRight: 'clamp' }
  );

  let d = '';
  let pathLen = 400;
  let tipX = x1;
  let tipY = y1;

  if (shape === 'underline' || shape === 'highlight') {
    const mx = (x1 + x2) / 2;
    const my = (y1 + y2) / 2 + (shape === 'highlight' ? 0 : 8);
    d = `M ${x1} ${y1} Q ${mx} ${my}, ${x2} ${y2}`;
    pathLen = Math.hypot(x2 - x1, y2 - y1) * 1.15;
    const t = drawProgress;
    tipX = (1 - t) * (1 - t) * x1 + 2 * (1 - t) * t * mx + t * t * x2;
    tipY = (1 - t) * (1 - t) * y1 + 2 * (1 - t) * t * my + t * t * y2;
  } else if (shape === 'checkmark') {
    const mx = x1 + (x2 - x1) * 0.36;
    const my = y2;
    d = `M ${x1} ${(y1 + y2) / 2} L ${mx} ${my} L ${x2} ${y1}`;
    pathLen = Math.hypot(mx - x1, my - (y1 + y2) / 2) + Math.hypot(x2 - mx, y1 - my) + 10;
    if (drawProgress < 0.4) {
      const t = drawProgress / 0.4;
      tipX = x1 + (mx - x1) * t;
      tipY = (y1 + y2) / 2 + (my - (y1 + y2) / 2) * t;
    } else {
      const t = (drawProgress - 0.4) / 0.6;
      tipX = mx + (x2 - mx) * t;
      tipY = my + (y1 - my) * t;
    }
  } else if (shape === 'arrow') {
    const cx = (x1 + x2) / 2;
    const cy = Math.min(y1, y2) - 45;
    const angle = Math.atan2(y2 - cy, x2 - cx);
    const ah = 22;
    const ax1 = x2 - ah * Math.cos(angle - 0.52);
    const ay1 = y2 - ah * Math.sin(angle - 0.52);
    const ax2 = x2 - ah * Math.cos(angle + 0.52);
    const ay2 = y2 - ah * Math.sin(angle + 0.52);
    d = `M ${x1} ${y1} Q ${cx} ${cy}, ${x2} ${y2} M ${ax1} ${ay1} L ${x2} ${y2} L ${ax2} ${ay2}`;
    pathLen = Math.hypot(x2 - x1, y2 - y1) * 1.45 + 60;
    const t = drawProgress;
    tipX = (1 - t) * (1 - t) * x1 + 2 * (1 - t) * t * cx + t * t * x2;
    tipY = (1 - t) * (1 - t) * y1 + 2 * (1 - t) * t * cy + t * t * y2;
  } else {
    // rough hand-drawn ellipse circle
    const cx = (x1 + x2) / 2;
    const cy = (y1 + y2) / 2;
    const rx = Math.max(24, Math.abs(x2 - x1) / 2);
    const ry = Math.max(24, Math.abs(y2 - y1) / 2);
    const pts: string[] = [];
    const steps = 36;
    for (let i = 0; i <= steps; i++) {
      const a = (i / steps) * Math.PI * 2.08 - Math.PI / 2;
      const wobble = 1 + Math.sin(i * 1.9) * 0.035;
      const px = cx + Math.cos(a) * rx * wobble;
      const py = cy + Math.sin(a) * ry * wobble;
      pts.push(`${i === 0 ? 'M' : 'L'} ${px.toFixed(1)} ${py.toFixed(1)}`);
    }
    d = pts.join(' ');
    pathLen = Math.PI * (3 * (rx + ry) - Math.sqrt((3 * rx + ry) * (rx + 3 * ry))) * 1.1;
    const aTip = drawProgress * Math.PI * 2.08 - Math.PI / 2;
    tipX = cx + Math.cos(aTip) * rx;
    tipY = cy + Math.sin(aTip) * ry;
  }

  const dashOffset = pathLen * (1 - drawProgress);
  const penOpacity =
    frame <= drawFrames
      ? 1
      : interpolate(frame, [drawFrames, drawFrames + 12], [1, 0], {
          extrapolateLeft: 'clamp',
          extrapolateRight: 'clamp',
        });

  return (
    <div style={{ position: 'absolute', inset: 0, pointerEvents: 'none', zIndex: 45, opacity: fadeOut }}>
      <svg width={1920} height={1080} viewBox="0 0 1920 1080" style={{ position: 'absolute', inset: 0 }}>
        {/* Soft highlighter glow underneath */}
        <path
          d={d}
          fill="none"
          stroke={color}
          strokeWidth={shape === 'highlight' ? strokeWidth * 3.2 : strokeWidth * 2.2}
          strokeLinecap="round"
          strokeLinejoin="round"
          strokeDasharray={pathLen}
          strokeDashoffset={dashOffset}
          opacity={shape === 'highlight' ? 0.32 : 0.18}
        />
        {/* Main ink stroke */}
        <path
          d={d}
          fill="none"
          stroke={color}
          strokeWidth={strokeWidth}
          strokeLinecap="round"
          strokeLinejoin="round"
          strokeDasharray={pathLen}
          strokeDashoffset={dashOffset}
        />
      </svg>

      {/* Stylized Moto Pen Pro / stylus gliding on the nib tip */}
      {penOpacity > 0.01 && (
        <div
          style={{
            position: 'absolute',
            left: tipX,
            top: tipY,
            transform: 'translate(-6px, -6px) rotate(-32deg)',
            transformOrigin: '6px 6px',
            opacity: penOpacity,
            filter: 'drop-shadow(0 12px 18px rgba(0,0,0,0.28))',
          }}
        >
          <svg width="110" height="28" viewBox="0 0 110 28">
            <polygon points="0,14 16,8 16,20" fill="#18181B" />
            <polygon points="0,14 7,11.5 7,16.5" fill={color} />
            <rect x="16" y="7" width="8" height="14" rx="2" fill="#D4D4D8" />
            <rect x="24" y="6" width="76" height="16" rx="5" fill="#27272A" />
            <rect x="36" y="6" width="6" height="16" fill={color} />
            <rect x="26" y="9" width="70" height="3" rx="1.5" fill="rgba(255,255,255,0.22)" />
            <rect x="98" y="7" width="10" height="14" rx="5" fill="#3F3F46" />
          </svg>
        </div>
      )}
    </div>
  );
};
