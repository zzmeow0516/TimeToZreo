"""Generate Chinese TTS audio files for countdown numbers 0-99 using edge-tts."""
# https://github.com/rany2/edge-tts
import asyncio
import edge_tts
import os

RAW_DIR = r"E:\TimeToZero\app\src\main\res\raw"
os.makedirs(RAW_DIR, exist_ok=True)

VOICE = "zh-CN-XiaoxiaoNeural"

async def generate(i):
    text = str(i)
    filename = f"n{i}.mp3"
    filepath = os.path.join(RAW_DIR, filename)
    c = edge_tts.Communicate(text, VOICE, rate="+20%")
    await c.save(filepath)
    print(f"Generated {filename}")

async def main():
    # Generate in batches of 10 to avoid rate limiting
    for batch_start in range(0, 100, 10):
        tasks = [generate(i) for i in range(batch_start, min(batch_start + 10, 100))]
        await asyncio.gather(*tasks)

    print("Done! 100 files generated.")

asyncio.run(main())
