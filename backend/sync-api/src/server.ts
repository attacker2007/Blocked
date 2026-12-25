import 'dotenv/config';
import express from 'express';
import helmet from 'helmet';
import { syncRouter } from './routes/sync.js';

const app = express();
app.use(helmet());
app.use(express.json({ limit: '512kb' }));

app.get('/health', (_req, res) => {
  res.json({ status: 'ok', service: 'blocked-sync-api' });
});

app.use(syncRouter);

const port = Number(process.env.PORT ?? 8787);
app.listen(port, () => {
  console.log(`Blocked Sync API listening on :${port}`);
});
