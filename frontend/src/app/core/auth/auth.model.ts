import { UserProfile } from '../models/user.model';

export interface Credentials {
  email: string;
  password: string;
}

/** The refresh token is never here: only in its httpOnly cookie. */
export interface TokenResponse {
  accessToken: string;
  accessTokenExpiresAt: string;
  sessionExpiresAt: string;
}

export interface LoginResponse extends TokenResponse {
  user: UserProfile;
}
