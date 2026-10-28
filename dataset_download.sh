set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$ROOT/data/"

if [ ! -d "$REPO" ]; then
  git clone https://github.com/pratikkayal/PlantDoc-Dataset.git "$REPO"
fi

echo "Downloaded Plant Doc dataset to $ROOT/data"
