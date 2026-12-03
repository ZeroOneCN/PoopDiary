#!/usr/bin/env node
/**
 * 便便日记排行榜服务。
 *
 * 零第三方依赖：只使用 Node 自带的 http 与 node:sqlite。
 * 启动：node server/server.mjs
 * 环境变量：PORT（默认 8787）、DB_FILE（默认 server/poop.db）
 *
 * 接口：
 *   POST /api/poop/session   { deviceId, action: start|ping|end|cancel, sessionId?, durationSec?, province?, city? }
 *   POST /api/poop/record    { deviceId, recordId, type, amount, feeling, durationSec, occurredAt, province, city }
 *   POST /api/poop/account   { deviceId, nickname?, code?, legacyDeviceId?, action?: logout }
 *   GET  /api/poop/board     ?deviceId=&scope=city|province|nation&window=today|week
 *   GET  /healthz
 */
import { createServer } from "node:http";
import { randomBytes, randomUUID } from "node:crypto";
import { DatabaseSync } from "node:sqlite";
import { mkdirSync } from "node:fs";
import { dirname, resolve } from "node:path";

const PORT = Number(process.env.PORT || 8787);
const DB_FILE = resolve(process.env.DB_FILE || "server/poop.db");
const LIVE_WINDOW_MS = 3 * 60 * 1000;
const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const BOARD_LIMIT = 30;

mkdirSync(dirname(DB_FILE), { recursive: true });
const db = new DatabaseSync(DB_FILE);
db.exec(`
  PRAGMA journal_mode = WAL;
  CREATE TABLE IF NOT EXISTS profile (
    id TEXT PRIMARY KEY,
    device_id TEXT UNIQUE NOT NULL,
    nickname TEXT NOT NULL DEFAULT '',
    avatar INTEGER NOT NULL DEFAULT 0,
    code TEXT UNIQUE NOT NULL,
    province TEXT NOT NULL DEFAULT '',
    city TEXT NOT NULL DEFAULT '',
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    last_seen_at INTEGER NOT NULL
  );
  CREATE TABLE IF NOT EXISTS session (
    id TEXT PRIMARY KEY,
    device_id TEXT NOT NULL,
    owner_key TEXT NOT NULL,
    province TEXT NOT NULL DEFAULT '',
    city TEXT NOT NULL DEFAULT '',
    started_at INTEGER NOT NULL,
    last_ping_at INTEGER NOT NULL,
    ended_at INTEGER,
    duration_sec INTEGER NOT NULL DEFAULT 0
  );
  CREATE TABLE IF NOT EXISTS record (
    id TEXT PRIMARY KEY,
    device_id TEXT NOT NULL,
    record_id TEXT NOT NULL,
    owner_key TEXT NOT NULL,
    province TEXT NOT NULL DEFAULT '',
    city TEXT NOT NULL DEFAULT '',
    type INTEGER NOT NULL DEFAULT 4,
    amount TEXT NOT NULL DEFAULT '中等',
    feeling TEXT NOT NULL DEFAULT '',
    duration_sec INTEGER NOT NULL DEFAULT 0,
    occurred_at INTEGER NOT NULL,
    created_at INTEGER NOT NULL,
    UNIQUE(device_id, record_id)
  );
  CREATE INDEX IF NOT EXISTS idx_session_city ON session(province, city, last_ping_at);
  CREATE INDEX IF NOT EXISTS idx_session_owner ON session(owner_key, last_ping_at);
  CREATE INDEX IF NOT EXISTS idx_record_city ON record(province, city, occurred_at);
  CREATE INDEX IF NOT EXISTS idx_record_owner ON record(owner_key, occurred_at);
  CREATE INDEX IF NOT EXISTS idx_profile_city ON profile(province, city);
`);

const ipCache = new Map();
const geoCache = new Map();

/** 通过经纬度反查省市，使用 OSM Nominatim，按约 2km 网格缓存 */
async function reverseGeocode(lat, lng) {
  const empty = { province: "", city: "" };
  if (!Number.isFinite(lat) || !Number.isFinite(lng)) return empty;
  const key = `${lat.toFixed(2)},${lng.toFixed(2)}`;
  const cached = geoCache.get(key);
  if (cached && cached.expiresAt > Date.now()) return cached.region;
  try {
    const res = await fetch(
      `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${lat}&lon=${lng}&accept-language=zh-CN`,
      {
        headers: { "User-Agent": "PoopDiary/1.0 (https://apps.01iot.top)" },
        signal: AbortSignal.timeout(3000),
      }
    );
    const row = await res.json();
    const tokens = String(row.display_name || "")
      .split(",")
      .map((item) => item.trim())
      .filter(Boolean);
    const province =
      tokens.find((item) => item.endsWith("省") || item.endsWith("自治区")) ||
      row.address?.state ||
      "";
    const city =
      tokens.find((item) => item.endsWith("市")) ||
      row.address?.city ||
      row.address?.town ||
      row.address?.county ||
      "";
    const region = { province: String(province).trim(), city: String(city).trim() };
    geoCache.set(key, { region, expiresAt: Date.now() + 24 * 60 * 60 * 1000 });
    return region;
  } catch {
    geoCache.set(key, { region: empty, expiresAt: Date.now() + 10 * 60 * 1000 });
    return empty;
  }
}


/** 东八区某天零点时间戳 */
function shanghaiDayStart(daysAgo = 0) {
  const offset = 8 * 60 * 60 * 1000;
  const shifted = new Date(Date.now() + offset);
  shifted.setUTCHours(0, 0, 0, 0);
  return shifted.getTime() - offset - daysAgo * 24 * 60 * 60 * 1000;
}

function isPrivateIp(ip) {
  const v = (ip || "").trim();
  if (!v) return true;
  if (v === "::1" || v === "127.0.0.1" || v === "localhost") return true;
  return (
    /^10\./.test(v) ||
    /^192\.168\./.test(v) ||
    /^172\.(1[6-9]|2\d|3[01])\./.test(v) ||
    /^169\.254\./.test(v) ||
    /^100\.(6[4-9]|[7-9]\d|1[01]\d|12[0-7])\./.test(v) ||
    /^(fc|fd|fe80)/i.test(v)
  );
}

async function resolveIpRegion(ip) {
  const empty = { province: "", city: "" };
  if (isPrivateIp(ip)) return empty;
  const cached = ipCache.get(ip);
  if (cached && cached.expiresAt > Date.now()) return cached.region;
  try {
    const res = await fetch(
      `http://ip-api.com/json/${encodeURIComponent(ip)}?lang=zh-CN&fields=status,country,regionName,city`,
      { signal: AbortSignal.timeout(2500) }
    );
    const row = await res.json();
    const region =
      row.status === "success" && row.country === "中国"
        ? { province: String(row.regionName || "").trim(), city: String(row.city || "").trim() }
        : empty;
    ipCache.set(ip, { region, expiresAt: Date.now() + 12 * 60 * 60 * 1000 });
    return region;
  } catch {
    ipCache.set(ip, { region: empty, expiresAt: Date.now() + 10 * 60 * 1000 });
    return empty;
  }
}

function normalizeDeviceId(value) {
  return typeof value === "string" && /^[A-Za-z0-9_-]{8,64}$/.test(value.trim()) ? value.trim() : null;
}

function normalizeNickname(value) {
  return typeof value === "string"
    ? value.replace(/[\u0000-\u001f\u007f]/g, "").trim().slice(0, 12)
    : "";
}

function normalizeRegion(value) {
  return typeof value === "string"
    ? value.replace(/[\u0000-\u001f\u007f]/g, "").trim().slice(0, 20)
    : "";
}

function generateCode() {
  for (let attempt = 0; attempt < 20; attempt += 1) {
    let code = "";
    const bytes = randomBytes(8);
    for (let i = 0; i < 8; i += 1) code += CODE_ALPHABET[bytes[i] % CODE_ALPHABET.length];
    if (!db.prepare("SELECT id FROM profile WHERE code = ?").get(code)) return code;
  }
  return `P${Date.now().toString(36).toUpperCase().slice(-7)}`;
}

function anonymousName(ownerKey) {
  const hash = randomHash(ownerKey);
  return `便友${hash}`;
}

/** 稳定短哈希，用于匿名昵称 */
function randomHash(text) {
  let h = 2166136261;
  for (let i = 0; i < text.length; i += 1) {
    h ^= text.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return (h >>> 0).toString(16).toUpperCase().padStart(8, "0").slice(0, 4);
}

function ownerOf(deviceId) {
  const profile = db.prepare("SELECT * FROM profile WHERE device_id = ?").get(deviceId);
  return { profile, ownerKey: profile ? profile.id : deviceId };
}

async function resolveRegion(profile, bodyProvince, bodyCity, ip, lat, lng) {
  let province = normalizeRegion(bodyProvince);
  let city = normalizeRegion(bodyCity);
  if (province || city) return { province, city };
  if (profile && (profile.province || profile.city)) {
    return { province: profile.province, city: profile.city };
  }
  const fromCoords = await reverseGeocode(Number(lat), Number(lng));
  if (fromCoords.province || fromCoords.city) return fromCoords;
  return resolveIpRegion(ip);
}

function touchProfile(deviceId, region) {
  const now = Date.now();
  const profile = db.prepare("SELECT id FROM profile WHERE device_id = ?").get(deviceId);
  if (!profile) return;
  if (region.province || region.city) {
    db.prepare(
      "UPDATE profile SET province = ?, city = ?, last_seen_at = ?, updated_at = ? WHERE id = ?"
    ).run(region.province, region.city, now, now, profile.id);
  } else {
    db.prepare("UPDATE profile SET last_seen_at = ? WHERE id = ?").run(now, profile.id);
  }
}

function startSession(deviceId, province, city) {
  const { profile, ownerKey } = ownerOf(deviceId);
  const now = Date.now();
  db.prepare("UPDATE session SET ended_at = ? WHERE device_id = ? AND ended_at IS NULL").run(now, deviceId);
  const id = randomUUID().replace(/-/g, "");
  db.prepare(
    "INSERT INTO session (id, device_id, owner_key, province, city, started_at, last_ping_at) VALUES (?, ?, ?, ?, ?, ?, ?)"
  ).run(id, deviceId, ownerKey, province, city, now, now);
  return { id, ownerKey, profile };
}

function saveRecord(deviceId, body, region) {
  const { ownerKey, profile } = ownerOf(deviceId);
  const now = Date.now();
  const type = Number.isFinite(Number(body.type)) ? Math.min(7, Math.max(1, Math.trunc(Number(body.type)))) : 4;
  const occurredRaw = Number(body.occurredAt) || now;
  const occurredAt = Math.min(now + 60_000, Math.max(now - 365 * 24 * 3600_000, occurredRaw));
  const duration = Math.max(0, Math.trunc(Number(body.durationSec) || 0));
  const amount = normalizeRegion(body.amount) || "中等";
  const feeling = normalizeRegion(body.feeling);
  db.prepare(`
    INSERT INTO record (id, device_id, record_id, owner_key, province, city, type, amount, feeling, duration_sec, occurred_at, created_at)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    ON CONFLICT(device_id, record_id) DO UPDATE SET
      type = excluded.type, amount = excluded.amount, feeling = excluded.feeling,
      duration_sec = excluded.duration_sec, occurred_at = excluded.occurred_at,
      province = excluded.province, city = excluded.city, owner_key = excluded.owner_key
  `).run(
    randomUUID().replace(/-/g, ""), deviceId, String(body.recordId || "").slice(0, 64), ownerKey,
    region.province, region.city, type, amount, feeling, duration, occurredAt, now
  );
  if (profile) touchProfile(deviceId, region);
}

function account(deviceId, nickname, code, legacyDeviceId) {
  const now = Date.now();
  const name = normalizeNickname(nickname);
  const syncCode = normalizeRegion(code).toUpperCase();
  const legacyMerged = Boolean(legacyDeviceId && legacyDeviceId !== deviceId);

  // 升级迁移：把旧随机设备 ID 的匿名记录并到新设备身份上。
  // 旧设备如果已经建过档案（设过昵称/登录过），不自动合并，让用户用同步码恢复。
  if (legacyMerged) {
    const legacyProfile = db.prepare("SELECT id FROM profile WHERE device_id = ?").get(legacyDeviceId);
    if (!legacyProfile) {
      db.prepare("UPDATE record SET owner_key = ? WHERE owner_key = ?").run(deviceId, legacyDeviceId);
      db.prepare("UPDATE session SET owner_key = ? WHERE owner_key = ?").run(deviceId, legacyDeviceId);
    }
  }

  if (syncCode) {
    const target = db.prepare("SELECT * FROM profile WHERE code = ?").get(syncCode);
    if (!target) return null;
    const current = db.prepare("SELECT * FROM profile WHERE device_id = ?").get(deviceId);
    db.exec("BEGIN");
    try {
      if (current && current.id !== target.id) {
        db.prepare("UPDATE record SET owner_key = ? WHERE owner_key = ?").run(target.id, current.id);
        db.prepare("UPDATE session SET owner_key = ? WHERE owner_key = ?").run(target.id, current.id);
        db.prepare("DELETE FROM profile WHERE id = ?").run(current.id);
      }
      db.prepare("UPDATE profile SET device_id = ?, nickname = ?, last_seen_at = ?, updated_at = ? WHERE id = ?")
        .run(deviceId, name || target.nickname, now, now, target.id);
      db.prepare("UPDATE record SET owner_key = ? WHERE owner_key = ?").run(target.id, deviceId);
      db.prepare("UPDATE session SET owner_key = ? WHERE owner_key = ?").run(target.id, deviceId);
      db.exec("COMMIT");
    } catch (error) {
      db.exec("ROLLBACK");
      throw error;
    }
    return { nickname: name || target.nickname, code: target.code, avatar: target.avatar, isNew: false, legacyMerged };
  }

  const existing = db.prepare("SELECT * FROM profile WHERE device_id = ?").get(deviceId);
  if (existing) {
    db.prepare("UPDATE profile SET nickname = ?, last_seen_at = ?, updated_at = ? WHERE id = ?")
      .run(name || existing.nickname, now, now, existing.id);
    // 领码前用 deviceId 作为 owner_key 写入的记录，要并回档案
    db.prepare("UPDATE record SET owner_key = ? WHERE owner_key = ?").run(existing.id, deviceId);
    db.prepare("UPDATE session SET owner_key = ? WHERE owner_key = ?").run(existing.id, deviceId);
    return { nickname: name || existing.nickname, code: existing.code, avatar: existing.avatar, isNew: false, legacyMerged };
  }

  const id = randomUUID().replace(/-/g, "");
  const newCode = generateCode();
  db.prepare(
    "INSERT INTO profile (id, device_id, nickname, avatar, code, province, city, created_at, updated_at, last_seen_at) VALUES (?, ?, ?, 0, ?, '', '', ?, ?, ?)"
  ).run(id, deviceId, name, newCode, now, now, now);
  db.prepare("UPDATE record SET owner_key = ? WHERE owner_key = ?").run(id, deviceId);
  db.prepare("UPDATE session SET owner_key = ? WHERE owner_key = ?").run(id, deviceId);
  return { nickname: name, code: newCode, avatar: 0, isNew: true, legacyMerged };
}

function logout(deviceId) {
  const profile = db.prepare("SELECT id FROM profile WHERE device_id = ?").get(deviceId);
  if (!profile) return;
  db.prepare("UPDATE profile SET device_id = ?, updated_at = ? WHERE id = ?")
    .run(`guest-${Date.now()}-${profile.id.slice(0, 6)}`, Date.now(), profile.id);
}

async function board(deviceId, scope, windowKey, ip, lat, lng) {
  const { profile, ownerKey: meKey } = ownerOf(deviceId);
  let region = profile && profile.city
    ? { province: profile.province, city: profile.city }
    : await reverseGeocode(Number(lat), Number(lng));
  if (!region.province && !region.city) region = await resolveIpRegion(ip);
  if (!region.province && !region.city) region = { province: "", city: "" };

  let effectiveScope = scope;
  if (effectiveScope === "city" && !region.city) effectiveScope = region.province ? "province" : "nation";
  if (effectiveScope === "province" && !region.province) effectiveScope = "nation";

  const cityOnly = effectiveScope === "city";
  const provinceOnly = effectiveScope === "province";
  const where = cityOnly
    ? "province = ? AND city = ?"
    : provinceOnly
      ? "province = ?"
      : "1 = 1";
  const params = cityOnly ? [region.province, region.city] : provinceOnly ? [region.province] : [];

  const now = Date.now();
  const todayStart = shanghaiDayStart(0);
  const weekStart = shanghaiDayStart(6);
  const windowStart = windowKey === "week" ? weekStart : todayStart;

  const live = db.prepare(
    `SELECT COUNT(*) AS n FROM session WHERE ${where} AND ended_at IS NULL AND last_ping_at >= ?`
  ).get(...params, now - LIVE_WINDOW_MS).n;

  const todayRows = db.prepare(
    `SELECT owner_key, type, duration_sec FROM record WHERE ${where} AND occurred_at >= ?`
  ).all(...params, todayStart);
  const weekRows = db.prepare(
    `SELECT owner_key, type, duration_sec FROM record WHERE ${where} AND occurred_at >= ?`
  ).all(...params, windowStart);

  const groups = new Map();
  for (const row of weekRows) {
    const item = groups.get(row.owner_key) || { count: 0, typeSum: 0, durationSum: 0 };
    item.count += 1;
    item.typeSum += row.type;
    item.durationSum += row.duration_sec;
    groups.set(row.owner_key, item);
  }
  const ranking = [...groups.entries()]
    .map(([key, value]) => ({ key, ...value }))
    .sort((a, b) => b.count - a.count || a.typeSum / a.count - b.typeSum / b.count);

  const topKeys = ranking.slice(0, BOARD_LIMIT).map((row) => row.key);
  const nameMap = new Map();
  if (topKeys.length > 0) {
    const placeholders = topKeys.map(() => "?").join(",");
    const rows = db.prepare(`SELECT id, nickname FROM profile WHERE id IN (${placeholders})`).all(...topKeys);
    for (const row of rows) nameMap.set(row.id, row.nickname);
  }

  const items = ranking.slice(0, BOARD_LIMIT).map((row, index) => ({
    rank: index + 1,
    name: nameMap.get(row.key) || anonymousName(row.key),
    count: row.count,
    avgType: Math.round((row.typeSum / row.count) * 10) / 10,
    avgDurationSec: Math.round(row.durationSum / row.count),
    isMe: row.key === meKey,
  }));

  const distribution = [0, 0, 0, 0, 0, 0, 0];
  let durationSum = 0;
  let durationCount = 0;
  for (const row of todayRows) {
    distribution[Math.min(6, Math.max(0, row.type - 1))] += 1;
    if (row.duration_sec > 0) {
      durationSum += row.duration_sec;
      durationCount += 1;
    }
  }

  const cityWhere = effectiveScope === "nation"
    ? "occurred_at >= ? AND city != ''"
    : "occurred_at >= ? AND city != '' AND province = ?";
  const cityParams = effectiveScope === "nation" ? [todayStart] : [todayStart, region.province];
  const cities = db.prepare(
    `SELECT city AS name, COUNT(*) AS count FROM record WHERE ${cityWhere} GROUP BY city ORDER BY count DESC LIMIT 8`
  ).all(...cityParams);

  const meToday = todayRows.filter((row) => row.owner_key === meKey).length;
  const meWeek = weekRows.filter((row) => row.owner_key === meKey).length;
  const meRankIndex = ranking.findIndex((row) => row.key === meKey);

  return {
    region: { ...region, resolved: Boolean(region.city) },
    scope: effectiveScope,
    window: windowKey,
    live,
    today: { records: todayRows.length, users: new Set(todayRows.map((r) => r.owner_key)).size },
    week: { records: weekRows.length, users: new Set(weekRows.map((r) => r.owner_key)).size },
    avgDurationSec: durationCount > 0 ? Math.round(durationSum / durationCount) : 0,
    distribution,
    items,
    cities,
    me: {
      name: (profile && profile.nickname) || anonymousName(meKey),
      today: meToday,
      week: meWeek,
      rank: meRankIndex >= 0 ? meRankIndex + 1 : 0,
      isGuest: !profile || !profile.nickname,
    },
    generatedAt: new Date().toISOString(),
  };
}

function clientIp(req) {
  const real = (req.headers["x-real-ip"] || "").trim();
  if (real) return real;
  const forwarded = (req.headers["x-forwarded-for"] || "").split(",").map((s) => s.trim()).filter(Boolean);
  if (forwarded.length > 0) return forwarded[forwarded.length - 1];
  return (req.socket.remoteAddress || "").replace(/^::ffff:/, "");
}

function send(res, status, body) {
  const text = JSON.stringify(body);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    "Access-Control-Allow-Origin": "*",
  });
  res.end(text);
}

function readBody(req) {
  return new Promise((resolveBody) => {
    let raw = "";
    req.on("data", (chunk) => {
      raw += chunk;
      if (raw.length > 64 * 1024) raw = raw.slice(0, 64 * 1024);
    });
    req.on("end", () => {
      try {
        resolveBody(JSON.parse(raw || "{}"));
      } catch {
        resolveBody(null);
      }
    });
  });
}

const server = createServer(async (req, res) => {
  const url = new URL(req.url || "/", "http://localhost");
  const path = url.pathname;
  const ip = clientIp(req);

  if (req.method === "OPTIONS") {
    res.writeHead(204, {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET,POST,OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
    });
    res.end();
    return;
  }

  try {
    if (req.method === "GET" && path === "/healthz") {
      send(res, 200, { ok: true, time: new Date().toISOString() });
      return;
    }

    if (req.method === "POST" && path === "/api/poop/session") {
      const body = await readBody(req);
      if (!body) return send(res, 400, { error: { code: "VALIDATION_FAILED", message: "请求体必须是 JSON" } });
      const deviceId = normalizeDeviceId(body.deviceId);
      if (!deviceId) return send(res, 400, { error: { code: "VALIDATION_FAILED", message: "deviceId 不合法" } });

      if (body.action === "start") {
        const { profile } = ownerOf(deviceId);
        const region = await resolveRegion(profile, body.province, body.city, ip, body.lat, body.lng);
        const session = startSession(deviceId, region.province, region.city);
        if (session.profile) touchProfile(deviceId, region);
        return send(res, 200, { ok: true, sessionId: session.id, region });
      }
      if (body.action === "ping") {
        const result = db.prepare(
          "UPDATE session SET last_ping_at = ? WHERE id = ? AND device_id = ? AND ended_at IS NULL"
        ).run(Date.now(), String(body.sessionId || ""), deviceId);
        return send(res, 200, { ok: result.changes > 0 });
      }
      if (body.action === "end" || body.action === "cancel") {
        const duration = body.action === "end" ? Math.max(0, Math.trunc(Number(body.durationSec) || 0)) : 0;
        const sessionId = String(body.sessionId || "");
        if (sessionId) {
          db.prepare(
            "UPDATE session SET ended_at = ?, duration_sec = ? WHERE id = ? AND device_id = ? AND ended_at IS NULL"
          ).run(Date.now(), duration, sessionId, deviceId);
        } else {
          db.prepare(
            "UPDATE session SET ended_at = ?, duration_sec = ? WHERE device_id = ? AND ended_at IS NULL"
          ).run(Date.now(), duration, deviceId);
        }
        return send(res, 200, { ok: true });
      }
      return send(res, 400, { error: { code: "VALIDATION_FAILED", message: "不支持的 action" } });
    }

    if (req.method === "POST" && path === "/api/poop/record") {
      const body = await readBody(req);
      if (!body) return send(res, 400, { error: { code: "VALIDATION_FAILED", message: "请求体必须是 JSON" } });
      const deviceId = normalizeDeviceId(body.deviceId);
      const recordId = typeof body.recordId === "string" ? body.recordId.trim().slice(0, 64) : "";
      if (!deviceId || !recordId || !Number.isFinite(Number(body.type))) {
        return send(res, 400, { error: { code: "VALIDATION_FAILED", message: "deviceId、recordId、type 必填" } });
      }
      const { profile } = ownerOf(deviceId);
      const region = await resolveRegion(profile, body.province, body.city, ip, body.lat, body.lng);
      saveRecord(deviceId, { ...body, recordId }, region);
      return send(res, 200, { ok: true });
    }

    if (req.method === "DELETE" && path === "/api/poop/record") {
      const deviceId = normalizeDeviceId(url.searchParams.get("deviceId"));
      const recordId = (url.searchParams.get("recordId") || "").trim().slice(0, 64);
      if (!deviceId || !recordId) {
        return send(res, 400, { error: { code: "VALIDATION_FAILED", message: "deviceId、recordId 必填" } });
      }
      const result = db.prepare("DELETE FROM record WHERE device_id = ? AND record_id = ?").run(deviceId, recordId);
      return send(res, 200, { ok: true, removed: result.changes });
    }

    if (req.method === "POST" && path === "/api/poop/account") {
      const body = await readBody(req);
      if (!body) return send(res, 400, { error: { code: "VALIDATION_FAILED", message: "请求体必须是 JSON" } });
      const deviceId = normalizeDeviceId(body.deviceId);
      if (!deviceId) return send(res, 400, { error: { code: "VALIDATION_FAILED", message: "deviceId 不合法" } });
      if (body.action === "logout") {
        logout(deviceId);
        return send(res, 200, { ok: true });
      }
      const result = account(deviceId, body.nickname, body.code, normalizeDeviceId(body.legacyDeviceId));
      if (!result) return send(res, 404, { error: { code: "NOT_FOUND", message: "同步码不存在" } });
      return send(res, 200, result);
    }

    if (req.method === "GET" && path === "/api/poop/board") {
      const deviceId = normalizeDeviceId(url.searchParams.get("deviceId"));
      if (!deviceId) return send(res, 400, { error: { code: "VALIDATION_FAILED", message: "deviceId 不合法" } });
      const scope = ["city", "province", "nation"].includes(url.searchParams.get("scope"))
        ? url.searchParams.get("scope")
        : "city";
      const windowKey = ["today", "week"].includes(url.searchParams.get("window"))
        ? url.searchParams.get("window")
        : "today";
      const result = await board(
        deviceId,
        scope,
        windowKey,
        ip,
        url.searchParams.get("lat"),
        url.searchParams.get("lng")
      );
      return send(res, 200, result);
    }

    send(res, 404, { error: { code: "NOT_FOUND", message: "接口不存在" } });
  } catch (error) {
    console.error("[poop] request failed", error);
    send(res, 500, { error: { code: "INTERNAL_ERROR", message: "服务处理失败" } });
  }
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`[poop] leaderboard server listening on http://0.0.0.0:${PORT}`);
  console.log(`[poop] database: ${DB_FILE}`);
});
