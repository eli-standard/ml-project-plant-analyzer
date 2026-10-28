# ml-project-plant-analyzer

## Setup

Make sure you have uv and git installed.

1. Install environment
```
uv sync
```

2. Download models
```
uv run model_downloads.py
```

3. Download dataset
```
bash dataset_download.sh
```

3. Inference test
```
uv run inference_test.py
```

## Models Used
|                     |EfficientNet-Lite0|MobileNetV2|MobileNetV3-Small|MobileNetV3-Large|MobileNetV4-Conv-Small|
|---------------------|------------------|-----------|-----------------|-----------------|----------------------|
|Parameters (ImageNet)|4.65M             |3.5M       |2.54M            |5.48M            |3.77M                 |

Note, number of parameters will likely significantly decrease on retraining since there will be less classes to predict.

## Helpful Reference Docs
[PyTorch Transfer Learning](https://docs.pytorch.org/tutorials/beginner/transfer_learning_tutorial)

[timm Retraining](https://timm.fast.ai/training)