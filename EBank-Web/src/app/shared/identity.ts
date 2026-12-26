import { Component } from '@angular/core';
import { initials } from '../core/format';
import { keycloak } from '../core/keycloak';

export function userName(): string {
  return (keycloak.tokenParsed?.['name'] as string) ?? (keycloak.tokenParsed?.['preferred_username'] as string) ?? '';
}

export function userEmail(): string {
  return (keycloak.tokenParsed?.['email'] as string) ?? '';
}

@Component({
  selector: 'app-identity',
  template: `<div class="identity"><span class="avatar">{{ avatar }}</span><div><b>{{ name }}</b><small>{{ email }}</small></div></div>`
})
export class Identity {
  protected readonly name = userName();
  protected readonly email = userEmail();
  protected readonly avatar = initials(this.name);
}
