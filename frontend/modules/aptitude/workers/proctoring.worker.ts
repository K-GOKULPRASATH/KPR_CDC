import * as cocoSsd from "@tensorflow-models/coco-ssd";
import * as blazeface from "@tensorflow-models/blazeface";
import * as tf from "@tensorflow/tfjs";
import type { ProctoringEventType } from "@/modules/aptitude/types/aptitude.types";

export interface WorkerViolation {
  eventType: ProctoringEventType;
  detail: string;
  metadata: Record<string, unknown>;
}

export type ProctoringWorkerOutput =
  | { kind: "MODEL_STATUS"; ready: boolean; error?: string }
  | {
      kind: "FRAME_ANALYSIS";
      personCount: number;
      faceCount: number;
      phoneDetected: boolean;
      violations: WorkerViolation[];
    };

let cocoSsdModel: cocoSsd.ObjectDetection | null = null;
let blazefaceModel: blazeface.BlazeFaceModel | null = null;
let lastNosePos: { x: number; y: number } | null = null;

async function loadModels(): Promise<void> {
  try {
    if (!cocoSsdModel) {
      cocoSsdModel = await cocoSsd.load();
    }
    if (!blazefaceModel) {
      blazefaceModel = await blazeface.load();
    }
    const statusMsg: ProctoringWorkerOutput = {
      kind: "MODEL_STATUS",
      ready: true,
    };
    self.postMessage(statusMsg);
  } catch (error) {
    const statusMsg: ProctoringWorkerOutput = {
      kind: "MODEL_STATUS",
      ready: false,
      error:
        error instanceof Error
          ? error.message
          : "Failed to load proctoring CV models.",
    };
    self.postMessage(statusMsg);
  }
}

const modelLoadingPromise = loadModels();

self.onmessage = async (event: MessageEvent<{ imageBitmap: ImageBitmap }>) => {
  const { imageBitmap } = event.data;
  let frameTensor: tf.Tensor3D | null = null;

  try {
    await modelLoadingPromise;
    if (!cocoSsdModel || !blazefaceModel) {
      return;
    }

    frameTensor = tf.browser.fromPixels(imageBitmap);
    const objectPredictions = await cocoSsdModel.detect(frameTensor);
    const personPredictions = objectPredictions.filter(
      (p) => p.class === "person"
    );
    const personCount = personPredictions.length;
    const phonePrediction = objectPredictions.find(
      (p) => p.class === "cell phone"
    );
    const phoneDetected = Boolean(phonePrediction);

    const violations: WorkerViolation[] = [];

    if (phoneDetected) {
      violations.push({
        eventType: "MOBILE_PHONE_DETECTED",
        detail: "A mobile phone was detected in the camera feed.",
        metadata: {
          source: "tfjs-worker",
          confidence: phonePrediction?.score ?? 0,
          personCount,
        },
      });
    }

    let faceCount = 0;

    if (personCount > 1) {
      lastNosePos = null;
      violations.push({
        eventType: "MULTIPLE_PEOPLE",
        detail: `Multiple people detected (${personCount}).`,
        metadata: {
          source: "tfjs-worker",
          personCount,
        },
      });
    } else {
      const facePredictions = await blazefaceModel.estimateFaces(
        frameTensor,
        false
      );
      faceCount = facePredictions.length;

      if (faceCount === 0) {
        lastNosePos = null;
        violations.push({
          eventType: "FACE_ABSENT",
          detail:
            personCount === 0
              ? "Candidate not detected in the camera feed."
              : "Candidate face is not visible or looking away from the screen.",
          metadata: {
            source: "tfjs-worker",
            personCount,
            faceCount,
          },
        });
      } else if (faceCount > 1) {
        lastNosePos = null;
        violations.push({
          eventType: "MULTIPLE_PEOPLE",
          detail: `Multiple faces detected (${faceCount}).`,
          metadata: {
            source: "tfjs-worker",
            personCount,
            faceCount,
          },
        });
      } else {
        const landmarks = facePredictions[0].landmarks as
          | number[][]
          | undefined;
        const nose = landmarks && landmarks.length > 2 ? landmarks[2] : null;
        if (nose && nose.length >= 2) {
          if (lastNosePos) {
            const dx = nose[0] - lastNosePos.x;
            const dy = nose[1] - lastNosePos.y;
            const dist = Math.hypot(dx, dy);
            if (dist > 150) {
              violations.push({
                eventType: "HEAD_MOVEMENT",
                detail: "Excessive head movement detected.",
                metadata: {
                  source: "tfjs-worker",
                  deltaPixels: Math.round(dist),
                },
              });
            }
          }
          lastNosePos = { x: nose[0], y: nose[1] };
        }
      }
    }

    const analysisMsg: ProctoringWorkerOutput = {
      kind: "FRAME_ANALYSIS",
      personCount,
      faceCount,
      phoneDetected,
      violations,
    };
    self.postMessage(analysisMsg);
  } catch (error) {
    console.error("Proctoring worker inference error:", error);
  } finally {
    frameTensor?.dispose();
    imageBitmap.close();
  }
};
