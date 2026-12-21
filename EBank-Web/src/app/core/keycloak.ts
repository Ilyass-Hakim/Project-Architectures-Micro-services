import Keycloak from 'keycloak-js';
import { config } from './config';

export const keycloak = new Keycloak(config.keycloak);

export function hasRole(role: 'CLIENT' | 'ADVISOR'): boolean {
  return keycloak.hasRealmRole(role);
}

export async function accessToken(): Promise<string> {
  await keycloak.updateToken(30);
  return keycloak.token ?? '';
}
