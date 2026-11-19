"""Measure backbone params/FLOPs (thop) and enrich benchmark CSV summary rows."""

from __future__ import annotations

import csv
import io
from pathlib import Path

import timm
import torch
from thop import profile
from torch import nn
from torchvision.models import efficientnet_b0, mobilenet_v2

ROOT = Path(__file__).resolve().parents[1]
RESULTS = ROOT / "benchmark_results"
NUM_CLASSES = 15


class DepthwiseSeparable(nn.Module):
    def __init__(self, cin: int, cout: int, stride: int):
        super().__init__()
        self.block = nn.Sequential(
            nn.Conv2d(cin, cin, 3, stride, 1, groups=cin, bias=False),
            nn.BatchNorm2d(cin),
            nn.ReLU(inplace=True),
            nn.Conv2d(cin, cout, 1, bias=False),
            nn.BatchNorm2d(cout),
            nn.ReLU(inplace=True),
        )

    def forward(self, x):
        return self.block(x)


class MobileNetV1(nn.Module):
    def __init__(self, num_classes: int = 15):
        super().__init__()
        layers: list[nn.Module] = [
            nn.Sequential(
                nn.Conv2d(3, 32, 3, 2, 1, bias=False),
                nn.BatchNorm2d(32),
                nn.ReLU(inplace=True),
            )
        ]
        cfg = [
            (64, 1),
            (128, 2),
            (128, 1),
            (256, 2),
            (256, 1),
            (512, 2),
            *[(512, 1)] * 5,
            (1024, 2),
            (1024, 1),
        ]
        cin = 32
        for cout, stride in cfg:
            layers.append(DepthwiseSeparable(cin, cout, stride))
            cin = cout
        self.features = nn.Sequential(*layers)
        self.pool = nn.AdaptiveAvgPool2d(1)
        self.classifier = nn.Sequential(nn.Dropout(0.2), nn.Linear(1024, num_classes))

    def forward(self, x):
        x = self.features(x)
        x = self.pool(x)
        x = torch.flatten(x, 1)
        return self.classifier(x)


def measure_model(model: nn.Module) -> tuple[int, int]:
    model.eval()
    x = torch.randn(1, 3, 224, 224)
    macs, params = profile(model, inputs=(x,), verbose=False)
    # thop reports MACs; conventional FLOPs ≈ 2 * MACs for conv/linear.
    flops = int(macs * 2)
    return int(params), flops


def measure() -> dict[str, dict[str, float]]:
    mv2 = mobilenet_v2(weights=None)
    mv2.classifier[1] = nn.Linear(mv2.last_channel, NUM_CLASSES)

    enb0 = efficientnet_b0(weights=None)
    enb0.classifier[1] = nn.Linear(enb0.classifier[1].in_features, NUM_CLASSES)

    ev2 = timm.create_model(
        "tf_efficientnetv2_b0", pretrained=False, num_classes=NUM_CLASSES
    )

    models = {
        "mobilenet_v1": MobileNetV1(NUM_CLASSES),
        "mobilenet_v2": mv2,
        "efficientnet_b0": enb0,
        "efficientnet_v2_b0": ev2,
    }

    stats: dict[str, dict[str, float]] = {}
    print("architecture,params,mparams,flops,gflops,macs")
    for key, model in models.items():
        params, flops = measure_model(model)
        macs = flops // 2
        stats[key] = {
            "params": params,
            "mparams": params / 1e6,
            "flops": flops,
            "gflops": flops / 1e9,
            "macs": macs,
        }
        s = stats[key]
        print(
            f"{key},{s['params']},{s['mparams']:.3f},{s['flops']},{s['gflops']:.3f},{s['macs']}"
        )
    return stats


def arch_key(model_id: str) -> str:
    for key in ("mobilenet_v1", "mobilenet_v2", "efficientnet_b0", "efficientnet_v2_b0"):
        if model_id.startswith(key):
            return key
    raise KeyError(model_id)


def enrich_csv(path: Path, stats: dict[str, dict[str, float]]) -> None:
    text = path.read_text(encoding="utf-8")
    summary, sep, preds = text.partition("\n# predictions\n")
    lines = [ln for ln in summary.splitlines() if ln.strip() and not ln.startswith("#")]
    reader = csv.DictReader(lines)
    base_fields = list(reader.fieldnames or [])
    extra = ["params", "mparams", "flops", "gflops", "macs"]
    fieldnames = [c for c in base_fields if c not in extra] + extra
    rows = []
    for row in reader:
        for c in extra:
            row.pop(c, None)
        s = stats[arch_key(row["model_id"])]
        row["params"] = str(s["params"])
        row["mparams"] = f"{s['mparams']:.3f}"
        row["flops"] = str(s["flops"])
        row["gflops"] = f"{s['gflops']:.3f}"
        row["macs"] = str(s["macs"])
        rows.append(row)

    buf = io.StringIO()
    writer = csv.DictWriter(buf, fieldnames=fieldnames, lineterminator="\n")
    writer.writeheader()
    writer.writerows(rows)

    parts = ["# summary", buf.getvalue().rstrip("\n")]
    if sep:
        parts.extend(["", "# predictions", preds.rstrip("\n")])
    path.write_text("\n".join(parts) + "\n", encoding="utf-8")


def write_comparison(paths: list[Path], stats: dict[str, dict[str, float]]) -> Path:
    out = RESULTS / "benchmark_comparison_with_flops.csv"
    fields = [
        "run",
        "eval_set",
        "model_id",
        "model_name",
        "image_count",
        "top1_accuracy_pct",
        "steady_state_mean_ms",
        "median_ms",
        "p95_ms",
        "init_ms",
        "first_inference_ms",
        "model_size_mb",
        "peak_pss_mb",
        "params",
        "mparams",
        "flops",
        "gflops",
        "macs",
    ]
    rows = []
    for path in paths:
        external = "195347" in path.name
        run = "20261118_195347" if external else "20261118_204406"
        eval_set = (
            "external_Test_Datasets_mapped"
            if external
            else "original_training_val_split"
        )
        text = path.read_text(encoding="utf-8")
        summary = text.split("# predictions")[0]
        lines = [ln for ln in summary.splitlines() if ln.strip() and not ln.startswith("#")]
        for row in csv.DictReader(lines):
            acc = float(row["top1_accuracy"]) * 100.0
            s = stats[arch_key(row["model_id"])]
            rows.append(
                {
                    "run": run,
                    "eval_set": eval_set,
                    "model_id": row["model_id"],
                    "model_name": row["model_name"],
                    "image_count": row["image_count"],
                    "top1_accuracy_pct": f"{acc:.2f}",
                    "steady_state_mean_ms": row["steady_state_mean_ms"],
                    "median_ms": row["median_ms"],
                    "p95_ms": row["p95_ms"],
                    "init_ms": row["init_ms"],
                    "first_inference_ms": row["first_inference_ms"],
                    "model_size_mb": row["model_size_mb"],
                    "peak_pss_mb": row["peak_pss_mb"],
                    "params": s["params"],
                    "mparams": f"{s['mparams']:.3f}",
                    "flops": s["flops"],
                    "gflops": f"{s['gflops']:.3f}",
                    "macs": s["macs"],
                }
            )
    with out.open("w", encoding="utf-8", newline="") as f:
        w = csv.DictWriter(f, fieldnames=fields)
        w.writeheader()
        w.writerows(rows)
    return out


def main() -> None:
    stats = measure()
    csvs = [
        RESULTS / "benchmarks" / "benchmark_20261118_195347.csv",
        RESULTS / "benchmark_20261118_204406.csv",
    ]
    existing = [p for p in csvs if p.exists()]
    for p in existing:
        enrich_csv(p, stats)
        print("updated", p)
    comp = write_comparison(existing, stats)
    print("wrote", comp)


if __name__ == "__main__":
    main()
