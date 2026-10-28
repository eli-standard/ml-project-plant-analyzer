import torch
import timm
from PIL import Image

IMAGE_PATH = "test.jpg"

MODEL_FILES = [
    "models/mobilenetv2_100_weights.pt",
    "models/mobilenetv3_large_100_weights.pt",
    "models/mobilenetv3_small_100_weights.pt",
    "models/mobilenetv4_conv_small_weights.pt",
    "models/efficientnet_lite0_weights.pt",
]

# Load the test image once
image = Image.open(IMAGE_PATH).convert("RGB")

# ImageNet class names (index -> label)
imagenet = timm.data.ImageNetInfo()

for model_file in MODEL_FILES:
    # 1. Load the saved file
    checkpoint = torch.load(model_file, map_location="cpu", weights_only=False)
    model_name = checkpoint["timm_name"]

    # 2. Build the model and load its weights
    model = timm.create_model(model_name, pretrained=False)
    model.load_state_dict(checkpoint["state_dict"])
    model.eval()

    # 3. Prepare the image the way this model expects (resize, crop, normalize)
    transform = timm.data.create_transform(**checkpoint["data_config"])
    input_tensor = transform(image).unsqueeze(0)   # shape: [1, 3, H, W]

    # 4. Run the model
    with torch.no_grad():
        output = model(input_tensor)

    # 5. Turn the output into a label and confidence
    probabilities = torch.softmax(output, dim=1)[0]
    best_index = int(torch.argmax(probabilities))
    confidence = float(probabilities[best_index])
    label = imagenet.index_to_description(best_index)

    print(f"{model_name}")
    print(f"  Prediction: {label}")
    print(f"  Confidence: {confidence:.1%}")
    print()