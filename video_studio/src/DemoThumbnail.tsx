import React from 'react';
import { AbsoluteFill, Img, staticFile } from 'remotion';

export const DemoThumbnail: React.FC<{
  heroFrame?: string;
  showPlayButton?: boolean;
}> = ({ heroFrame = 'media/frames/frame_05.jpg', showPlayButton = true }) => {
  return (
    <AbsoluteFill
      style={{
        backgroundColor: '#F3EFE7',
        backgroundImage:
          'radial-gradient(rgba(24,24,27,0.09) 1.5px, transparent 0)',
        backgroundSize: '28px 28px',
        fontFamily: "'Inter', -apple-system, BlinkMacSystemFont, sans-serif",
        overflow: 'hidden',
      }}
    >
      {/* Subtle diagonal color accent wash */}
      <div
        style={{
          position: 'absolute',
          right: -120,
          top: -120,
          width: 720,
          height: 720,
          borderRadius: '50%',
          background: 'radial-gradient(circle, rgba(37,99,235,0.22) 0%, transparent 70%)',
        }}
      />
      <div
        style={{
          position: 'absolute',
          left: -140,
          bottom: -160,
          width: 600,
          height: 600,
          borderRadius: '50%',
          background: 'radial-gradient(circle, rgba(245,158,11,0.18) 0%, transparent 70%)',
        }}
      />

      {/* Right side: angled tablet mockup with real screen capture */}
      <div
        style={{
          position: 'absolute',
          right: -36,
          top: 96,
          width: 740,
          height: 492,
          borderRadius: 28,
          backgroundColor: '#18181B',
          padding: 16,
          boxShadow: '0 34px 70px rgba(0,0,0,0.34), 0 8px 20px rgba(0,0,0,0.16)',
          transform: 'rotate(-2.5deg)',
        }}
      >
        <div
          style={{
            width: '100%',
            height: '100%',
            borderRadius: 16,
            overflow: 'hidden',
            position: 'relative',
            backgroundColor: '#111',
          }}
        >
          <Img
            src={staticFile(heroFrame)}
            style={{ width: '100%', height: '100%', objectFit: 'cover' }}
          />
          {showPlayButton && (
            <div
              style={{
                position: 'absolute',
                inset: 0,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                backgroundColor: 'rgba(0,0,0,0.14)',
              }}
            >
              <div
                style={{
                  width: 96,
                  height: 96,
                  borderRadius: '50%',
                  backgroundColor: 'rgba(239, 68, 68, 0.94)',
                  boxShadow: '0 14px 34px rgba(0,0,0,0.38)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  border: '4px solid #FAF8F4',
                }}
              >
                <svg width="38" height="38" viewBox="0 0 38 38" style={{ marginLeft: 5 }}>
                  <polygon points="8,4 34,19 8,34" fill="#FFFFFF" />
                </svg>
              </div>
            </div>
          )}
        </div>
      </div>

      {/* Left side: paper-cutout hero title card */}
      <div
        style={{
          position: 'absolute',
          left: 52,
          top: 96,
          width: 560,
          transform: 'rotate(-1.8deg)',
        }}
      >
        {/* Tape */}
        <div
          style={{
            position: 'absolute',
            top: -16,
            left: 110,
            width: 116,
            height: 28,
            backgroundColor: 'rgba(235, 224, 195, 0.85)',
            transform: 'rotate(-3deg)',
            boxShadow: '0 2px 6px rgba(0,0,0,0.08)',
            zIndex: 3,
          }}
        />
        <div
          style={{
            backgroundColor: '#FAF8F4',
            borderRadius: 16,
            padding: '34px 34px 30px 34px',
            border: '2px solid rgba(24,24,27,0.14)',
            boxShadow: '0 22px 48px rgba(24,22,18,0.22)',
          }}
        >
          <div
            style={{
              display: 'inline-block',
              padding: '6px 14px',
              borderRadius: 999,
              backgroundColor: '#2563EB',
              color: '#FFF',
              fontSize: 17,
              fontWeight: 800,
              letterSpacing: '0.07em',
              textTransform: 'uppercase',
              marginBottom: 18,
            }}
          >
            v1.6.2 • Open Source
          </div>
          <div
            style={{
              fontSize: 64,
              fontWeight: 900,
              lineHeight: 0.98,
              color: '#18181B',
              letterSpacing: '-0.035em',
            }}
          >
            Student
            <br />
            Notes
          </div>
          <svg width="320" height="16" viewBox="0 0 320 16" style={{ marginTop: 14, display: 'block' }}>
            <path
              d="M4 10 C 90 2, 220 14, 316 6"
              stroke="#EF4444"
              strokeWidth="6"
              strokeLinecap="round"
              fill="none"
            />
          </svg>
          <div
            style={{
              marginTop: 18,
              fontSize: 25,
              fontWeight: 700,
              color: '#3F3F46',
              lineHeight: 1.28,
            }}
          >
            144Hz Android Tablet Notes
            <br />
            <span style={{ color: '#2563EB' }}>Jetpack Ink • PDF Graph • FSRS</span>
          </div>
        </div>
      </div>

      {/* Bottom feature strip */}
      <div
        style={{
          position: 'absolute',
          left: 58,
          bottom: 42,
          display: 'flex',
          gap: 14,
        }}
      >
        {['100% Offline', 'Moto Pad 60 Pro', 'Zero API Fees'].map((label) => (
          <div
            key={label}
            style={{
              backgroundColor: '#18181B',
              color: '#FAF8F4',
              padding: '9px 18px',
              borderRadius: 10,
              fontSize: 19,
              fontWeight: 800,
              boxShadow: '0 8px 20px rgba(0,0,0,0.16)',
            }}
          >
            {label}
          </div>
        ))}
      </div>
    </AbsoluteFill>
  );
};
