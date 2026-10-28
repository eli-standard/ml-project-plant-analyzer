from pathlib import Path
 
import timm
import torch

MODEL_NAMES = ["mobilenetv2_100.ra_in1k", "mobilenetv3_large_100.ra_in1k", "mobilenetv3_small_100.lamb_in1k", "mobilenetv4_conv_small.e2400_r224_in1k", "efficientnet_lite0.ra_in1k"]
OUT_NAME = "weights"
WEIGHTS_DIR = Path("models")


def main():
    for model_name in MODEL_NAMES:
        print(f"Downloading {model_name} from Hugging Face ...")
        model = timm.create_model(model_name, pretrained=True)

        total = sum(p.numel() for p in model.parameters())
        head = sum(p.numel() for p in model.get_classifier().parameters())
        print(f"Params: {total / 1e6:.2f}M ({total:,})")
        print(f"  classifier head: {head:,}  ->  backbone only: {(total - head) / 1e6:.2f}M")

        cfg = timm.data.resolve_model_data_config(model)
        WEIGHTS_DIR.mkdir(exist_ok=True)
        path = WEIGHTS_DIR / f"{model_name.split('.')[0]}_weights.pt"
        torch.save({"timm_name": model_name, "data_config": cfg, "state_dict": model.state_dict()}, path)
        print(f"Saved -> {path}")

if __name__ == "__main__":
    main()