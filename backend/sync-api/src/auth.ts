import type { NextFunction, Request, Response } from 'express';
import jwt from 'jsonwebtoken';

const JWT_SECRET = process.env.JWT_SECRET;
if (!JWT_SECRET || JWT_SECRET.length < 32) {
  throw new Error('JWT_SECRET must be set and at least 32 characters long');
}

export interface AuthClaims {
  sub: string;
  deviceId: string;
}

declare global {
  namespace Express {
    interface Request {
      auth?: AuthClaims;
    }
  }
}

export function requireAuth(req: Request, res: Response, next: NextFunction): void {
  const header = req.header('Authorization');
  if (!header || !header.startsWith('Bearer ')) {
    res.status(401).json({ error: 'missing_bearer_token' });
    return;
  }
  const token = header.slice('Bearer '.length).trim();
  try {
    const decoded = jwt.verify(token, JWT_SECRET!) as AuthClaims;
    if (!decoded.sub || !decoded.deviceId) {
      res.status(401).json({ error: 'invalid_token_claims' });
      return;
    }
    req.auth = decoded;
    next();
  } catch {
    res.status(401).json({ error: 'invalid_or_expired_token' });
  }
}
