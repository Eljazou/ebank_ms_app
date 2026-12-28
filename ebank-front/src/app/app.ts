import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { BOT_LINKS } from './bots.config';
import { AuthService } from './auth/auth.service';

interface NavLink {
  path: string;
  label: string;
  icon: string;
}

const CLIENT_LINKS: NavLink[] = [
  { path: '/credits/mine', label: 'Mes demandes', icon: '▤' },
  { path: '/credits/new', label: 'Demander un crédit', icon: '+' },
  { path: '/statements/mine', label: 'Mes relevés', icon: '▦' },
  { path: '/telegram', label: 'Lier Telegram', icon: '⇄' },
  { path: '/chat', label: 'Assistant IA', icon: '✦' }
];

const ADVISOR_LINKS: NavLink[] = [
  { path: '/advisor/credits', label: 'Demandes de crédit', icon: '▤' },
  { path: '/advisor/dashboard', label: 'Tableau de bord', icon: '◧' },
  { path: '/advisor/operations', label: 'Opérations live', icon: '◷' },
  { path: '/advisor/statements', label: 'Relevés mensuels', icon: '▦' },
  { path: '/overview', label: 'Vue d\'ensemble', icon: '◉' },
  { path: '/customers', label: 'Clients', icon: '◎' },
  { path: '/accounts', label: 'Comptes', icon: '▥' },
  { path: '/chat', label: 'Assistant IA', icon: '✦' }
];

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App {
  auth = inject(AuthService);
  bots = BOT_LINKS;

  links = computed(() => this.auth.isAdvisor() ? ADVISOR_LINKS : this.auth.isClient() ? CLIENT_LINKS : []);
  roleLabel = computed(() => this.auth.isAdvisor() ? 'Conseiller' : this.auth.isClient() ? 'Client' : '');
}
