"""Package the supplied artwork at native Android densities."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageOps

def generate():
    source = Image.open(Path("artwork") / "logo-bms.png").convert("RGBA")
    # Keep the BMS lettering legible in Android's monochrome status bar.
    detail = source.resize((1254, 1254), Image.Resampling.LANCZOS)
    region = Image.new("L", detail.size)
    draw = ImageDraw.Draw(region)
    draw.polygon([(409,321),(682,321),(775,367),(814,421),(822,483),
        (806,542),(785,574),(805,606),(823,648),(823,695),(798,743),
        (752,783),(752,652),(713,576),(477,577),(409,629)], fill=255)
    draw.polygon([(245,1053),(347,804),(467,602),(506,578),(530,578),
        (613,666),(699,577),(753,577),(753,790),(688,790),(687,669),
        (610,757),(516,662)],fill=255)
    draw.polygon([(252,1056),(349,927),(451,813),(497,801),(826,801),
        (758,870),(534,870),(517,892),(710,892),(688,960),(581,1056)],
        fill=255)
    ink = ImageOps.grayscale(detail).point(lambda v: 255 if v > 104 else 0)
    mono = Image.new("RGBA", detail.size, "white")
    mono.putalpha(Image.composite(ink, Image.new("L", detail.size), region))
    mono = ImageOps.pad(mono.crop(mono.getbbox()), (768, 768), color=(0,0,0,0))
    source.resize((512,512), Image.Resampling.LANCZOS).save("entrega/Icono B-Music Studio.png", optimize=True)
    for density, scale in (("ldpi",.75),("mdpi",1),("hdpi",1.5),("xhdpi",2),("xxhdpi",3),("xxxhdpi",4)):
        folder = Path("res") / ("drawable-" + density)
        folder.mkdir(exist_ok=True)
        for name, image, dp in (("studio_mark",source,48),("studio_status",mono,24)):
            size = round(scale*dp)
            image.resize((size,size),Image.Resampling.LANCZOS).save(folder/(name+".png"),optimize=True)

if __name__ == "__main__":
    generate()
