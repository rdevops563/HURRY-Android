import express from 'express';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';
import OpenAI from 'openai';

const app = express();
app.use(helmet());
app.use(express.json({ limit: '32kb' }));
app.use(rateLimit({ windowMs: 60_000, limit: 30 }));

const apiKey = process.env.OPENAI_API_KEY;
if (!apiKey) throw new Error('Set OPENAI_API_KEY in the backend environment.');
const openai = new OpenAI({ apiKey });

app.get('/health', (_req, res) => res.json({ status: 'ok', service: 'JARVIC' }));
app.post('/chat', async (req, res) => {
  try {
    const messages = Array.isArray(req.body?.messages) ? req.body.messages : [];
    if (!messages.length || messages.length > 13) return res.status(400).json({ error: 'Invalid conversation history.' });
    const safeMessages = messages.map(m => ({
      role: m.role === 'assistant' ? 'assistant' : 'user',
      content: String(m.content ?? '').slice(0, 4000)
    }));
    const response = await openai.chat.completions.create({
      model: process.env.OPENAI_MODEL || 'gpt-4.1-mini',
      messages: [
        { role: 'system', content: 'You are JARVIC, a helpful personal Android assistant. Reply naturally in the language the user uses, supporting Hindi and English. Never claim to have performed a phone action unless the app explicitly confirms it. Ask for confirmation before consequential actions.' },
        ...safeMessages
      ],
      temperature: 0.7
    });
    res.json({ reply: response.choices[0]?.message?.content || 'I could not form a reply.' });
  } catch (error) {
    console.error('JARVIC request failed:', error.message);
    res.status(500).json({ error: 'AI service temporarily unavailable.' });
  }
});

const port = Number(process.env.PORT || 3000);
app.listen(port, () => console.log(`JARVIC backend listening on ${port}`));
