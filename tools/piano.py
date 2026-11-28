"""Rebuild the offline practice piano. Requires numpy, scipy and imageio-ffmpeg."""
from concurrent.futures import ThreadPoolExecutor
from fractions import Fraction
from pathlib import Path
from urllib.parse import quote
from urllib.request import urlopen
import subprocess

import imageio_ffmpeg
import numpy as np
from scipy.signal import resample_poly

SOURCE = "https://raw.githubusercontent.com/sfzinstruments/SalamanderGrandPiano/3382bf9496bba2486f5ab0de55a264d1dfc38404/"
OUTPUT = Path("assets/piano")
RATE = 32000
FFMPEG = imageio_ffmpeg.get_ffmpeg_exe()


def fundamental(pcm, expected):
    # Select only the fundamental, independently of louder string harmonics.
    section = pcm[int(.18*RATE):int(1.12*RATE)]
    length = 262144
    spectrum = np.abs(np.fft.rfft(section*np.hanning(len(section)), length))
    lo, hi = [round(expected*r*length/RATE) for r in (.966, 1.035)]
    peak = lo + np.argmax(spectrum[lo:hi+1])
    a, b, c = np.log(spectrum[peak-1:peak+2]+1e-10)
    return (peak + .5*(a-c)/(a-2*b+c))*RATE/length


def ffmpeg(args, data):
    return subprocess.run([FFMPEG, "-hide_banner", "-loglevel", "error", "-y", *args],
                          input=data, stdout=subprocess.PIPE, check=True).stdout


def render(base):
    name = ["C","D#","F#","A"][base%12//3] + str(base//12-1) + "v8.flac"
    with urlopen(SOURCE+"Samples/"+quote(name), timeout=60) as r:
        raw = r.read()
    pcm = np.frombuffer(ffmpeg(["-i","pipe:0","-t","3.3","-ar",str(RATE),"-ac","1",
                                "-f","f32le","pipe:1"],raw), dtype="<f4")
    expected = 440*2**((base-69)/12)
    pitch = fundamental(pcm, expected)
    for midi in range(max(36,base-1), min(83,base+1)+1):
        goal = 440*2**((midi-69)/12)
        # Resample the original performance offline. Only a one-semitone shift is needed.
        scale = pitch/goal
        ratio = Fraction(scale).limit_denominator(800)
        note = resample_poly(pcm,ratio.numerator,ratio.denominator)[:round(RATE*2.25)]
        # A short held note with a smooth damper tail that keeps the original attack.
        release = int(.72*RATE)
        note[-release:] *= np.linspace(1,0,release)**2
        note *= .58/max(1e-5,np.abs(note).max())
        path = OUTPUT/(str(midi)+".ogg")
        ffmpeg(["-f","f32le","-ac","1","-ar",str(RATE),"-i","pipe:0","-c:a","libvorbis",
                "-q:a","4",str(path)], note.astype("<f4").tobytes())
        decoded = np.frombuffer(ffmpeg(["-i",str(path),"-f","f32le","pipe:1"],None),dtype="<f4")
        cents = 1200*np.log2(fundamental(decoded,goal)/goal)
        if abs(cents)>8 or len(decoded)<2.2*RATE:
            raise ValueError(f"{midi}: {cents:.1f} cents, {len(decoded)} frames")
    return name


if __name__ == "__main__":
    OUTPUT.mkdir(parents=True,exist_ok=True)
    with ThreadPoolExecutor(max_workers=3) as pool:
        for name in pool.map(render,range(36,85,3)):
            print(name,flush=True)
