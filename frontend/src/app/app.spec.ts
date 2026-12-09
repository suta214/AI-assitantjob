import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AgentSettings } from './core/models';
import { validateAgentSettings } from './features/settings/agent-tab';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([])],
    }).compileComponents();
  });

  it('crée le composant racine', () => {
    const fixture = TestBed.createComponent(App);
    expect(fixture.componentInstance).toBeTruthy();
  });
});

describe('validateAgentSettings', () => {
  const valid: AgentSettings = {
    mode: 'ASSISTED',
    dailySendQuota: 5,
    searchHour: 8,
    timezone: 'Africa/Casablanca',
    followUpDays: 7,
    activeFrom: 8,
    activeTo: 20,
  };

  it('accepte des paramètres valides', () => {
    expect(validateAgentSettings(valid)).toBe('');
  });

  it('refuse un quota supérieur à 20', () => {
    expect(validateAgentSettings({ ...valid, dailySendQuota: 21 })).toContain('quota');
  });

  it('refuse un délai de relance inférieur à 3 jours', () => {
    expect(validateAgentSettings({ ...valid, followUpDays: 2 })).toContain('relance');
  });

  it('exige un fuseau horaire', () => {
    expect(validateAgentSettings({ ...valid, timezone: ' ' })).toContain('fuseau');
  });
});
