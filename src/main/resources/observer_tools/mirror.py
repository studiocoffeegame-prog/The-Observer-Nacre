"""Explicit OpenCV alternative for a single local mirror session."""
import sys
import time
import cv2

def capture(index):
    camera = cv2.VideoCapture(index, cv2.CAP_DSHOW if sys.platform == "win32" else cv2.CAP_ANY)
    try:
        if not camera.isOpened():
            return 3
        stream = sys.stdout.buffer
        stream.write(b"NSM1")
        deadline = time.monotonic() + 30
        while time.monotonic() < deadline:
            before = time.monotonic()
            ok, frame = camera.read()
            if not ok:
                return 4
            h, w = frame.shape[:2]
            crop_w, crop_h = min(w, h*4//3), min(h, w*3//4)
            left, top = (w-crop_w)//2, (h-crop_h)//2
            frame = cv2.resize(frame[top:top+crop_h, left:left+crop_w], (256, 192))
            stream.write(cv2.cvtColor(frame, cv2.COLOR_BGR2BGRA).tobytes())
            stream.flush()
            time.sleep(max(0, 0.1 - (time.monotonic()-before)))
    finally:
        camera.release()
    return 0

if __name__ == "__main__":
    index = int(sys.stdin.readline())
    sys.exit(capture(index) if 0 <= index <= 7 else 2)
