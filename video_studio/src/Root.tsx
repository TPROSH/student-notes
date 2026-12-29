import React from 'react';
import { Composition, Still } from 'remotion';
import { StudentNotesDemo } from './StudentNotesDemo';
import { DemoThumbnail } from './DemoThumbnail';
import {
  CHAPTERS,
  CUTOUTS,
  FPS,
  PEN_ANNOTATIONS,
  TOTAL_DURATION_FRAMES,
  ZOOMS,
} from './directorCues';
import transcriptData from '../transcript/transcript.json';

export const RemotionRoot: React.FC = () => {
  return (
    <>
      <Composition
        id="StudentNotesDemo"
        component={StudentNotesDemo}
        durationInFrames={TOTAL_DURATION_FRAMES}
        fps={FPS}
        width={1920}
        height={1080}
        defaultProps={{
          chapters: CHAPTERS,
          cutouts: CUTOUTS,
          penAnnotations: PEN_ANNOTATIONS,
          zooms: ZOOMS,
          segments: (transcriptData as { segments: any[] }).segments || [],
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
