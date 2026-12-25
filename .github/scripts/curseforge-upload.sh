#!/usr/bin/env bash
# Uploads one jar to CurseForge: curseforge-upload.sh <jar> <metadata.json>
# Needs TOKEN and PROJECT in the environment.
set -euo pipefail
if [[ -z "${TOKEN:-}" || -z "${PROJECT:-}" ]]; then
	echo "::error::Set the secret CURSEFORGE_TOKEN and the variable CURSEFORGE_PROJECT_ID, then re-run this job"
	exit 1
fi
curl --silent --show-error --fail-with-body --max-time 300 \
	-H "X-Api-Token: $TOKEN" \
	-F "metadata=<$2" \
	-F "file=@$1" \
	"${CURSEFORGE_URL:-https://minecraft.curseforge.com}/api/projects/$PROJECT/upload-file"
