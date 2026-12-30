import { mediaHeader } from "../functions/_shared/budget.ts";

Deno.test("quiz imports match file signatures to accepted MIME types", () => {
  for (const [mime, header] of [
    ["image/jpeg", "\xff\xd8\xff\xe0"],
    ["image/png", "\x89PNG\r\n\x1a\n"],
    ["image/webp", "RIFF1234WEBP"],
    ["application/pdf", "%PDF-1.7"],
  ]) {
    if (!mediaHeader(btoa(header), mime)) throw new Error(mime);
    if (mediaHeader(btoa("plain text"), mime)) throw new Error("mismatched header");
  }
  if (mediaHeader("not base64", "image/png")) throw new Error("invalid encoding");
});
