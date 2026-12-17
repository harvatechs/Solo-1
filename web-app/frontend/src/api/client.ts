import { BrandConfig, EnhancementParams, HealthStatus, SessionRecord } from "../types";

async function parseJsonOrThrow<T>(res: Response): Promise<T> {
  if (!res.ok) {
    let message = `Request failed (${res.status})`;
    try {
      const err = await res.json();
      if (err?.detail) {
        message = typeof err.detail === "string" ? err.detail : JSON.stringify(err.detail);
      }
    } catch {
      // keep default status text
    }
    throw new Error(message);
  }
  return res.json() as Promise<T>;
}

export async function fetchHealth(): Promise<HealthStatus> {
  const res = await fetch("/api/health");
  return parseJsonOrThrow<HealthStatus>(res);
}

export async function fetchBrandConfig(): Promise<BrandConfig> {
  const res = await fetch("/api/brand");
  return parseJsonOrThrow<BrandConfig>(res);
}

export async function saveBrandConfig(cfg: BrandConfig): Promise<BrandConfig> {
  const res = await fetch("/api/brand", {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(cfg),
  });
  return parseJsonOrThrow<BrandConfig>(res);
}

export async function fetchSessions(): Promise<SessionRecord[]> {
  const res = await fetch("/api/sessions");
  const data = await parseJsonOrThrow<{ sessions: SessionRecord[] }>(res);
  return data.sessions;
}

export async function enhanceAudioFile(file: File, params: EnhancementParams): Promise<SessionRecord> {
  const form = new FormData();
  form.append("file", file);
  form.append("variant", params.variant);
  form.append("profile", params.profile);
  if (params.profile === "custom") {
    form.append("custom_lufs", String(params.customLufs));
  }
  form.append("true_peak_db", String(params.truePeakDb));
  form.append("channel_mode", params.channelMode);
  form.append("balance_channels", String(params.balanceChannels));

  const res = await fetch("/api/enhance", {
    method: "POST",
    body: form,
  });
  return parseJsonOrThrow<SessionRecord>(res);
}

export async function toggleSessionActive(id: string): Promise<SessionRecord> {
  const res = await fetch(`/api/sessions/${encodeURIComponent(id)}/toggle`, {
    method: "PATCH",
  });
  return parseJsonOrThrow<SessionRecord>(res);
}

export async function deleteSessionById(id: string): Promise<void> {
  const res = await fetch(`/api/sessions/${encodeURIComponent(id)}`, {
    method: "DELETE",
  });
  await parseJsonOrThrow<{ deleted: string }>(res);
}
