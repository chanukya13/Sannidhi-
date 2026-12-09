const languages = {
  en: 'simple Indian English',
  hi: 'simple everyday Hindi',
  te: 'natural everyday Telugu'
};
const videoId = /^[\w-]{11}$/;
const privateQuestion = /\b(?:otp|password|aadhaar|passcode|bank account|card number)\b|ओटीपी|पासवर्ड|आधार|ఓటీపీ|పాస్‌వర్డ్|ఆధార్/iu;

async function upstream(url, key, options, timeout) {
  const response = await fetch(url, {
    ...options,
    redirect: 'error',
    signal: AbortSignal.timeout(timeout),
    headers: { 'x-goog-api-key': key, ...options?.headers }
  });
  if (!response.ok) throw new Error('Provider unavailable');
  return response.json();
}

async function answer(question, language, key) {
  const model = 'gemini-3.1-flash-lite';
  const result = await upstream(
    `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`, key, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text:
          `You are Sannidhi, a voice companion for older adults. Answer in ${languages[language]}, in 1 to 3 short plain-text sentences. Be accurate and say when unsure. Do not claim access to phone actions, private information, or live data. Give only general information on health, legal, or financial topics. Never ask for personal data or credentials.`
        }] },
        contents: [{ role: 'user', parts: [{ text: question }] }],
        generationConfig: { temperature: 0.3, maxOutputTokens: 384, thinkingConfig: { thinkingLevel: 'MINIMAL' } }
      })
    }, 4200
  );
  const parts = result.candidates?.[0]?.content?.parts ?? [];
  return { answer: parts.filter(part => !part.thought && typeof part.text === 'string').map(part => part.text).join('').slice(0, 1400) };
}

async function videos(query, language, key) {
  const base = 'https://www.googleapis.com/youtube/v3/';
  const search = new URLSearchParams({
    part: 'id', type: 'video', maxResults: '12', order: 'relevance', safeSearch: 'strict',
    regionCode: 'IN', relevanceLanguage: language, q: query
  });
  const matching = await upstream(base + 'search?' + search, key, undefined, 2400);
  const ids = [...new Set((matching.items ?? []).map(item => item.id?.videoId).filter(id => videoId.test(id ?? '')))];
  if (!ids.length) return { candidates: [] };
  const details = new URLSearchParams({ part: 'snippet,statistics,status,contentDetails', id: ids.join(',') });
  const result = await upstream(base + 'videos?' + details, key, undefined, 2400);
  return {
    candidates: (result.items ?? []).flatMap(item => {
      const rank = ids.indexOf(item.id);
      const region = item.contentDetails?.regionRestriction;
      if (rank < 0 || !item.snippet?.title || item.status?.privacyStatus !== 'public'
        || item.status.uploadStatus !== 'processed' || region?.blocked?.includes('IN')
        || (region?.allowed && !region.allowed.includes('IN'))) return [];
      return [{
        id: item.id, rank, title: item.snippet.title, channel: item.snippet.channelTitle ?? '',
        likes: Number(item.statistics?.likeCount ?? -1), views: Number(item.statistics?.viewCount ?? 0)
      }];
    })
  };
}

export function nativeIntegrations() {
  const budgets = new Map();
  return async function handle(req, res, service) {
    const send = (status, result = {}) => {
      res.writeHead(status, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' });
      res.end(JSON.stringify(result));
    };
    if (req.method !== 'POST') return send(405);
    if (req.headers.origin) return send(403);
    if (!(req.headers['content-type'] ?? '').startsWith('application/json')) return send(415);
    const isAnswer = service === 'answer';
    const key = (isAnswer ? process.env.GEMINI_API_KEY : process.env.YOUTUBE_DATA_API_KEY)?.trim();
    if (!key) return send(503);

    let size = 0;
    const chunks = [];
    for await (const chunk of req) {
      size += chunk.length;
      if (size > 5000) return send(413);
      chunks.push(chunk);
    }
    let body;
    try { body = JSON.parse(Buffer.concat(chunks)); }
    catch { return send(400); }
    const text = typeof body?.text === 'string' ? body.text.trim() : '';
    const language = body?.language;
    if (!Object.hasOwn(languages, language) || !text || text.length > (isAnswer ? 900 : 180)
      || (isAnswer && (privateQuestion.test(text) || /\d{6}/.test(text)))) return send(400);

    const now = new Date();
    const day = now.toISOString().slice(0, 10);
    const minute = Math.floor(now.getTime() / 60000);
    const budget = budgets.get(service) ?? { inFlight: 0 };
    if (budget.day !== day) Object.assign(budget, { day, today: 0 });
    if (budget.minute !== minute) Object.assign(budget, { minute, recent: 0 });
    budgets.set(service, budget);
    if (budget.inFlight >= 3 || budget.recent >= 8 || budget.today >= (isAnswer ? 100 : 65)) return send(429);
    budget.inFlight++;
    budget.recent++;
    budget.today++;
    try {
      return send(200, await (isAnswer ? answer(text, language, key) : videos(text, language, key)));
    } catch {
      return send(502);
    } finally {
      budget.inFlight--;
    }
  };
}
