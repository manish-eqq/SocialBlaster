#!/bin/bash
# Mark campaign task as done - same API as app uses (form-urlencoded)
# Replace DEVICE_UNIQUE_ID and CAMPAIGN_ID with real values.

curl -X POST "https://mcpserver.bol7.com/api/v1/social-blaster/campaigns/complete/" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "device_unique_id=YOUR_DEVICE_ANDROID_ID" \
  -d "campaign_id=YOUR_CAMPAIGN_UUID" \
  -d "status=COMPLETED" \
  -d "user_notes=Completed via app"

# Optional fields (uncomment if needed):
#   -d "screenshot_url=https://example.com/screenshot.png"
#   -d "error_message=Optional error if status=FAILED"

# Status can be: COMPLETED | FAILED | SKIPPED
