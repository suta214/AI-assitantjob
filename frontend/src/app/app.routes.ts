import { Routes } from '@angular/router';
import { adminGuard, authGuard, guestGuard, onboardingCompletedGuard } from './core/guards/auth.guards';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },

  // Pages publiques
  {
    path: 'login',
    canActivate: [guestGuard],
    title: 'Connexion · OpportunityAI',
    loadComponent: () => import('./features/auth/login').then((m) => m.LoginPage),
  },
  {
    path: 'register',
    canActivate: [guestGuard],
    title: 'Créer un compte · OpportunityAI',
    loadComponent: () => import('./features/auth/register').then((m) => m.RegisterPage),
  },
  {
    path: 'forgot-password',
    title: 'Mot de passe oublié · OpportunityAI',
    loadComponent: () => import('./features/auth/forgot-password').then((m) => m.ForgotPasswordPage),
  },
  {
    path: 'reset-password',
    title: 'Nouveau mot de passe · OpportunityAI',
    loadComponent: () => import('./features/auth/reset-password').then((m) => m.ResetPasswordPage),
  },

  // Onboarding (connecté, hors coque principale)
  {
    path: 'onboarding',
    canActivate: [authGuard],
    title: 'Premiers pas · OpportunityAI',
    loadComponent: () => import('./features/onboarding/onboarding').then((m) => m.OnboardingPage),
  },

  // Application (connecté + onboarding terminé)
  {
    path: '',
    canActivate: [authGuard, onboardingCompletedGuard],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      {
        path: 'dashboard',
        title: 'Tableau de bord · OpportunityAI',
        loadComponent: () => import('./features/dashboard/dashboard').then((m) => m.DashboardPage),
      },
      {
        path: 'campaigns',
        title: 'Campagnes · OpportunityAI',
        loadComponent: () => import('./features/campaigns/campaign-list').then((m) => m.CampaignListPage),
      },
      {
        path: 'campaigns/new',
        title: 'Nouvelle campagne · OpportunityAI',
        loadComponent: () => import('./features/campaigns/campaign-edit').then((m) => m.CampaignEditPage),
      },
      {
        path: 'campaigns/:id',
        title: 'Campagne · OpportunityAI',
        loadComponent: () => import('./features/campaigns/campaign-edit').then((m) => m.CampaignEditPage),
      },
      {
        path: 'jobs',
        title: 'Opportunités · OpportunityAI',
        loadComponent: () => import('./features/jobs/job-list').then((m) => m.JobListPage),
      },
      {
        path: 'jobs/:id',
        title: "Détail de l'offre · OpportunityAI",
        loadComponent: () => import('./features/jobs/job-detail').then((m) => m.JobDetailPage),
      },
      {
        path: 'applications',
        title: 'Candidatures · OpportunityAI',
        loadComponent: () => import('./features/applications/application-list').then((m) => m.ApplicationListPage),
      },
      {
        path: 'applications/:id',
        title: 'Dossier de candidature · OpportunityAI',
        loadComponent: () => import('./features/applications/application-detail').then((m) => m.ApplicationDetailPage),
      },
      {
        path: 'profile',
        title: 'Profil · OpportunityAI',
        loadComponent: () => import('./features/profile/profile-page').then((m) => m.ProfilePage),
      },
      {
        path: 'preferences',
        title: 'Préférences · OpportunityAI',
        loadComponent: () => import('./features/preferences/preferences-page').then((m) => m.PreferencesPage),
      },
      {
        path: 'settings',
        title: 'Paramètres · OpportunityAI',
        loadComponent: () => import('./features/settings/settings-page').then((m) => m.SettingsPage),
      },
      {
        path: 'agenda',
        title: 'Échéances · OpportunityAI',
        loadComponent: () => import('./features/agenda/agenda-page').then((m) => m.AgendaPage),
      },
      {
        path: 'notifications',
        title: 'Notifications · OpportunityAI',
        loadComponent: () => import('./features/notifications/notifications-page').then((m) => m.NotificationsPage),
      },
      {
        path: 'admin',
        canActivate: [adminGuard],
        title: 'Administration · OpportunityAI',
        loadComponent: () => import('./features/admin/admin-page').then((m) => m.AdminPage),
      },
    ],
  },

  {
    path: '**',
    title: 'Page introuvable · OpportunityAI',
    loadComponent: () => import('./features/not-found').then((m) => m.NotFoundPage),
  },
];
