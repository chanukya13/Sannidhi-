import test from 'node:test';
import assert from 'node:assert/strict';
import { createServer } from '../server.js';

test('native service fallbacks, private questions and official provider requests', async (t) => {
  const server = createServer();
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  const origin = 'http://127.0.0.1:' + server.address().port;
  const fetchLocal = globalThis.fetch;
  const post = (route, body, headers = {}) => fetchLocal(origin + '/api/native/' + route, {
    method: 'POST', headers: { 'Content-Type': 'application/json', ...headers }, body: JSON.stringify(body)
  });
  t.after(() => new Promise(resolve => server.close(resolve)));
  const ask = { text: 'Why does the moon change shape?', language: 'te' };
  const video = { text: 'Paneer recipe', language: 'hi' };
  const savedKeys = [process.env.GEMINI_API_KEY, process.env.YOUTUBE_DATA_API_KEY];
  const restore = (name, value) => value === undefined ? delete process.env[name] : process.env[name] = value;
  t.after(() => {
    restore('GEMINI_API_KEY', savedKeys[0]);
    restore('YOUTUBE_DATA_API_KEY', savedKeys[1]);
  });
  delete process.env.GEMINI_API_KEY;
  delete process.env.YOUTUBE_DATA_API_KEY;
  assert.equal((await post('answer', ask)).status, 503);
  assert.equal((await post('videos', video)).status, 503);
  assert.equal((await post('answer', ask, { Origin: 'https://another.example' })).status, 403);
  assert.equal((await fetchLocal(origin + '/api/native/answer')).status, 405);

  process.env.GEMINI_API_KEY = 'test-gemini-key';
  process.env.YOUTUBE_DATA_API_KEY = 'test-youtube-key';
  const requests = [];
  t.mock.method(globalThis, 'fetch', async (url, init) => {
    const target = new URL(url);
    requests.push([target, init]);
    if (target.hostname === 'generativelanguage.googleapis.com') {
      if (JSON.parse(init.body).contents[0].parts[0].text === 'Why is the sky blue?') return new Response(null, { status: 429 });
      return Response.json({ candidates: [{ content: { parts: [{ text: 'internal thought', thought: true }, { text: 'చంద్రుడి వెలుతురు కనిపించే భాగం మారుతుంది.' }] } }] });
    }
    if (target.pathname.endsWith('/search')) return Response.json({ items: [
      { id: { videoId: 'abcdefghijk' } }, { id: { videoId: 'bcdefghijkl' } }, { id: { videoId: 'invalid' } }
    ] });
    return Response.json({ items: [
      { id: 'abcdefghijk', snippet: { title: 'Paneer recipe', channelTitle: 'Cooking' }, statistics: { likeCount: '12', viewCount: '62' }, status: { privacyStatus: 'public', uploadStatus: 'processed' } },
      { id: 'bcdefghijkl', snippet: { title: 'Paneer recipe' }, status: { privacyStatus: 'public', uploadStatus: 'processed' }, contentDetails: { regionRestriction: { blocked: ['IN'] } } }
    ] });
  });
  assert.equal((await post('answer', { ...ask, text: 'What is the OTP?' })).status, 400);
  assert.equal((await post('answer', { ...ask, language: 'invalid' })).status, 400);
  assert.equal(requests.length, 0);
  assert.match((await (await post('answer', ask)).json()).answer, /చంద్రుడి/);
  assert.equal(requests[0][0].pathname, '/v1beta/models/gemini-3.1-flash-lite:generateContent');
  assert.equal(requests[0][1].headers['x-goog-api-key'], 'test-gemini-key');
  assert.match(JSON.parse(requests[0][1].body).systemInstruction.parts[0].text, /Telugu/);
  assert.equal((await post('answer', { ...ask, text: 'Why is the sky blue?' })).status, 502);
  const result = await post('videos', video);
  assert.equal(result.headers.get('cache-control'), 'no-store');
  assert.deepEqual((await result.json()).candidates, [
    { id: 'abcdefghijk', title: 'Paneer recipe', channel: 'Cooking', likes: 12, views: 62, rank: 0 }
  ]);
  assert.equal(requests[2][0].searchParams.get('q'), video.text);
  assert.equal(requests[2][0].searchParams.has('key'), false);
  assert.equal(requests[2][1].headers['x-goog-api-key'], 'test-youtube-key');
  for (let i = 0; i < 6; i++) assert.equal((await post('answer', ask)).status, 200);
  assert.equal((await post('answer', ask)).status, 429);
});
