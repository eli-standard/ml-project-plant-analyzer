# ml-project-plant-analyzer

## Setup

Make sure you have uv and git installed. You'll also need a kaggle API token and unar or yz set up for the initial download (or I can just send you the data).

1. Install environment
```
uv sync
```

2. Download datasets
```
bash dataset_download.sh   # This will take a very long time and might need some debugging depending on what you do or don't have installed
```

3. Combine datasets
```
uv run combine_data.py
```

## Models Used
|                                  |MobileNet|MobileNetV2|EfficientNetB0|EfficientNetV2B0|
|----------------------------------|---------|-----------|--------------|----------------|
|Parameters                        |4.3M     |3.5M       |5.3M          |7.2M            |
|Depth                             |55       |105        |132           |?               |
|Time (ms) per inference step (CPU)|22.6     |25.9       |46.0          |?               |

If there's a ? it's bc it's not listed on the keras website for some reason.

Note, this will definitely decrease on retraining since there'll be a lot less classes for us compared to ImageNet.

## Helpful Reference Docs
[Retraining Keras](https://keras.io/guides/transfer_learning/)

[Retraining Tensorflow](https://www.tensorflow.org/tutorials/images/transfer_learning)