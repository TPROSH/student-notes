import React from 'react';
import { Composition, Still } from 'remotion';
import { StudentNotesDemo } from './StudentNotesDemo';
import { DemoThumbnail } from './DemoThumbnail';
import { CHAPTERS, CUTOUTS, PEN_ANNOTATIONS, ZOOMS, DURATION_SECONDS, FPS } from './timeline';
import transcriptData from '../transcript/transcript.json';

export const RemotionRoot: React.FC = () => {
  return (
    <>
      <Composition
        id="StudentNotesDemo"
        component={StudentNotesDemo}
        durationInFrames={Math.round(DURATION_SECONDS * FPS)}
        fps={FPS}
        width={1920}
        height={1080}
        defaultProps={{
          chapters: CHAPTERS,
          cutouts: CUTOUTS,
          penAnnotations: PEN_ANNOTATIONS,
          zooms: ZOOMS,
          segments: (transcriptData as { segments: any[] }).segments || [],
          audioOffsetFrames: 0,
        }}
      />
      <Still
        id="DemoThumbnail"
        component={DemoThumbnail}
        width={1280}
        height={720}
        defaultProps={{
          heroFrame: 'media/frames/frame_390s.jpg',
          showPlayButton: true,
        }}
      />
      <Still
        id="DemoThumbnailClean"
        component={DemoThumbnail}
        width={1280}
        height={720}
        defaultProps={{
          heroFrame: 'media/frames/frame_390s.jpg',
          showPlayButton: false,
        }}
      />
    </>
  );
};
