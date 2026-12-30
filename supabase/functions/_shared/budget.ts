export async function reserveGeneration(url: string, key: string, user: string, feature: "quick" | "full") {
  try {
    const response = await fetch(new URL("/rest/v1/rpc/reserve_ai_request", url), {
      method: "POST", redirect: "error", signal: AbortSignal.timeout(6000),
      headers: { apikey: key, Authorization: "Bearer " + key, "Content-Type": "application/json" },
      body: JSON.stringify({ p_feature: feature, p_user: user }),
    });
    if (response.ok) {
      const accepted = await response.json();
      if (accepted === true) return null;
      if (accepted === false) return { status: 429, error: "AI usage limit reached. Please try again later." };
    }
  } catch { /* Avoid recording credentials or response contents. */ }
  return { status: 503, error: "Could not verify the AI allowance. Try again shortly." };
}

export function mediaHeader(data: string, mime: string): boolean {
  if (!data || data.length % 4 !== 0 || /[^a-zA-Z0-9+/=]/.test(data)) return false;
  try {
    const bytes = atob(data.slice(0, 24));
    switch (mime) {
      case "application/pdf": return bytes.startsWith("%PDF-");
      case "image/jpeg": return bytes.startsWith("\xff\xd8\xff");
      case "image/png": return bytes.startsWith("\x89PNG\r\n\x1a\n");
      case "image/webp": return bytes.startsWith("RIFF") && bytes.slice(8,12) === "WEBP";
      default: return false;
    }
  } catch { return false; }
}
