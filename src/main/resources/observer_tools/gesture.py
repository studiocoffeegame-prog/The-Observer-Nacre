"""One consented, local capture. No frames are written or sent anywhere."""
import sys
import time
import cv2
import mediapipe as mp

def hands_above_shoulders(points):
    # MediaPipe Pose: left/right shoulder, then left/right wrist.
    for shoulder, wrist in ((11, 15), (12, 16)):
        if min(points[shoulder].visibility, points[wrist].visibility) < 0.70:
            return False
        if points[wrist].y > points[shoulder].y - 0.045:
            return False
    return True

def main(index):
    cap = cv2.VideoCapture(index, cv2.CAP_DSHOW)
    try:
        if not cap.isOpened():
            return 2
        with mp.solutions.pose.Pose(model_complexity=1, enable_segmentation=False) as model:
            deadline = time.monotonic() + 10
            since = None
            while time.monotonic() < deadline:
                ok, frame = cap.read()
                if not ok:
                    return 2
                result = model.process(cv2.cvtColor(frame, cv2.COLOR_BGR2RGB))
                now = time.monotonic()
                if result.pose_landmarks and hands_above_shoulders(result.pose_landmarks.landmark):
                    since = now if since is None else since
                    if now - since >= 0.45:
                        print("hands", flush=True)
                        return 0
                else:
                    since = None
    finally:
        cap.release()
    return 1

if __name__ == "__main__":
    sys.exit(main(int(sys.argv[1])))
