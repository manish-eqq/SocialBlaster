# Mark as Done API – Developer Guide

Use this when integrating the "Mark as Done" / Complete Campaign Task API in the mobile app.

---

## Endpoint

| Item | Value |
|------|--------|
| **URL** | `https://mcpserver.bol7.com/api/v1/social-blaster/campaigns/complete/` |
| **Method** | `POST` |
| **Content-Type** | `application/x-www-form-urlencoded` |

---

## Request Body (form fields)

| Field | Required | Description |
|-------|----------|-------------|
| `device_unique_id` | **Yes** | Same Android device ID that was sent during device registration (e.g. Android ID). |
| `campaign_id` | **Yes** | Campaign UUID (the one received in FCM payload as `campaign_id`). |
| `status` | **Yes** | One of: `COMPLETED`, `FAILED`, `SKIPPED` |
| `user_notes` | No | Optional text (e.g. "Done via app"). |
| `screenshot_url` | No | Optional URL if you upload a screenshot. |
| `error_message` | No | Use when `status=FAILED` to send reason. |

All values must be **strings**. UUID format for `campaign_id`: `xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx`.

---

## cURL Example

```bash
curl -X POST "https://mcpserver.bol7.com/api/v1/social-blaster/campaigns/complete/" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "device_unique_id=7a7689d03a4b4bf1" \
  -d "campaign_id=d1fe72f1-dc4e-40ec-a186-5aa6d23e7809" \
  -d "status=COMPLETED" \
  -d "user_notes=Task completed"
```

---

## Success Response (200 OK)

```json
{
  "message": "Campaign task updated successfully",
  "assignment_id": "uuid-of-assignment",
  "status": "COMPLETED",
  "campaign_status": "COMPLETED"
}
```

---

## Error Responses – What They Mean

### 1. `400 Bad Request` – Validation failed

```json
{
  "error": "Validation failed",
  "details": { "device_unique_id": ["This field is required."], ... }
}
```

**Fix:** Send all **required** fields: `device_unique_id`, `campaign_id`, `status`. Check field names (snake_case) and Content-Type `application/x-www-form-urlencoded`.

---

### 2. `404` – "Device not found"

```json
{ "error": "Device not found" }
```

**Meaning:** No device in our DB with this `device_unique_id`.

**Fix:**
- Use the **exact same** `device_unique_id` that was sent when the user registered the device (same value that goes in register API).
- Ensure the user has registered the device first (via API key / QR) before marking any campaign done.

---

### 3. `404` – "Campaign not found or does not belong to device's user"

```json
{ "error": "Campaign not found or does not belong to device's user" }
```

**Meaning:** Either the campaign UUID doesn’t exist, **or** the campaign was created by a **different user** than the one who owns the device (device is tied to the user of the API key used at registration).

**Fix:**
- Use the **exact** `campaign_id` received in the FCM push (data payload) for this device. Don’t hardcode or mix campaign IDs from other accounts.
- Ensure **same account** is used: device registered with User A’s API key → only campaigns created by User A can be marked done by that device. Different dashboard account = different user = this error.

---

### 4. `404` – "Campaign assignment not found"

```json
{ "error": "Campaign assignment not found" }
```

**Meaning:** This campaign was never assigned to this device (no assignment record for this device + campaign).

**Fix:**
- Only mark done campaigns that were **actually sent to this device** via FCM. Use the `campaign_id` (and if you have it, `assignment_id`) from the **same** FCM notification this device received.
- Don’t use a campaign ID from another device or from the dashboard without that campaign being sent to this device.

---

## Checklist for Developer

- [ ] Using **POST** and URL: `https://mcpserver.bol7.com/api/v1/social-blaster/campaigns/complete/`
- [ ] Header: `Content-Type: application/x-www-form-urlencoded`
- [ ] Sending **string** values for all fields (no raw numbers for IDs).
- [ ] `device_unique_id` = same value used at **device registration** (e.g. Android ID).
- [ ] `campaign_id` = **exact** UUID from the **FCM data payload** for the task this device received.
- [ ] `status` = one of `COMPLETED`, `FAILED`, `SKIPPED`.
- [ ] User has **registered** the device (same account) and the **campaign was sent to this device** from the same account.

If all the above are correct and it still fails, share the **exact request** (URL, body, and if possible device_unique_id and campaign_id without sensitive data) and the **full response body** so we can debug.
