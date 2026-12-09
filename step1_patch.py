import re

with open("feature/capture/src/main/kotlin/app/reelvocab/app/reelvocab/feature/capture/CaptureActivity.kt", "r") as f:
    content = f.read()

# Wait, the path is feature/capture/src/main/kotlin/app/reelvocab/feature/capture/CaptureActivity.kt
