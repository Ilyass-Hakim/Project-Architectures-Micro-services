import { Component } from '@angular/core';
import { EmptyState } from './shared/empty-state';

@Component({
  selector: 'app-no-access',
  imports: [EmptyState],
  template: `
    <section class="panel" style="max-width:490px;margin:12vh auto">
      <app-empty icon="alert" title="Accès non autorisé" text="Votre identifiant n’est rattaché à aucun espace E-Bank. Contactez votre agence." />
    </section>
  `
})
export class NoAccess {}
