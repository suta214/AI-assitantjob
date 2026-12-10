import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { AgentRun, AgentSettings, AgentState, Page } from '../models';
import { silent } from '../http/context';
import { toParams } from '../util';

@Injectable({ providedIn: 'root' })
export class AgentService {
  private readonly http = inject(HttpClient);

  get(): Observable<AgentState> {
    return this.http.get<AgentState>('/api/agent', { context: silent() });
  }

  updateSettings(settings: AgentSettings): Observable<AgentState> {
    return this.http.put<AgentState>('/api/agent/settings', settings);
  }

  run(): Observable<AgentRun> {
    return this.http.post<AgentRun>('/api/agent/run', null);
  }

  pause(): Observable<AgentState> {
    return this.http.post<AgentState>('/api/agent/pause', null);
  }

  resume(): Observable<AgentState> {
    return this.http.post<AgentState>('/api/agent/resume', null);
  }

  stop(): Observable<AgentState> {
    return this.http.post<AgentState>('/api/agent/stop', null);
  }

  runs(page = 0, size = 20): Observable<Page<AgentRun>> {
    return this.http.get<Page<AgentRun>>('/api/agent/runs', { params: toParams({ page, size }), context: silent() });
  }
}
