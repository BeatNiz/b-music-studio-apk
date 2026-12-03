"""Export Open-Unmix HQ magnitudes to per-source int8 masks for Android.

Build-time only: torch 2.8, openunmix 1.3, onnx and onnxruntime.
The regular APK build consumes the three existing lib/umxhq/*.onnx files.
"""
import hashlib
from pathlib import Path
import urllib.request
import torch
from openunmix import model, utils
from onnxruntime.quantization import quantize_dynamic, QuantType

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / ".build/umx"
MODELS = ROOT / "lib/umxhq"
WEIGHTS = {
    "vocals": "b62c91cedbc7a066f1778ead5b5cecb377aa3a46a31af1cce7c5c8769339d083",
    "drums": "9619578f885c54737cb0234f9f9a4a679ee4f31438fd77fd1dbe02bb16c2da0a",
    "bass": "8d85a5bd3f996a8867fca0e8442e077e5a3f5ec747a6112742452a8f347b39c8",
}


class Mask(torch.nn.Module):
    def __init__(self, network):
        super().__init__()
        self.network = network

    def forward(self, frames):
        magnitude = frames.permute(1, 2, 0).unsqueeze(0)
        estimate = self.network(magnitude)[0].permute(2, 0, 1)
        return (estimate / frames.clamp(min=1e-8)).clamp(0, 1)


if __name__ == "__main__":
    torch.set_num_threads(2)
    WORK.mkdir(exist_ok=True)
    MODELS.mkdir(exist_ok=True)
    for name, digest in WEIGHTS.items():
        path = WORK / f"{name}-{digest[:8]}.pth"
        if not path.exists():
            urllib.request.urlretrieve(f"https://zenodo.org/records/3370489/files/{path.name}", path)
        if hashlib.sha256(path.read_bytes()).hexdigest() != digest:
            raise ValueError(f"Peso incorrecto para {name}")
        network = model.OpenUnmix(nb_bins=2049, nb_channels=2, hidden_size=512,
                                  max_bin=utils.bandwidth_to_max_bin(44100,4096,16000))
        state = torch.load(path, map_location="cpu", weights_only=True)
        network.load_state_dict({key: state[key] for key in network.state_dict()}, strict=True)
        fp = WORK / (name+".onnx")
        torch.onnx.export(Mask(network.eval()).eval(), torch.ones(128,2,2049), str(fp),
                          input_names=["magnitude"], output_names=["mask"],
                          dynamo=False, opset_version=17)
        quantize_dynamic(str(fp),str(MODELS/(name+".onnx")),weight_type=QuantType.QUInt8)
        fp.unlink()

