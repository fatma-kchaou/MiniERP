import { Injectable, NgZone, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

/**
 * Client Server-Sent Events qui passe par la gateway AVEC le jeton JWT.
 * (EventSource ne permet pas d'envoyer l'en-tête Authorization : on lit le flux avec fetch.)
 * Reconnexion automatique après une coupure (service redémarré, réseau).
 */
@Injectable({ providedIn: 'root' })
export class LiveStreamService {
  private zone = inject(NgZone);

  /** path relatif à l'API, ex. '/products/low-stock/stream' ; event = nom de l'événement SSE attendu. */
  stream<T>(path: string, event: string, onStatus?: (open: boolean) => void, retryMs = 5000): Observable<T> {
    return new Observable<T>((subscriber) => {
      let controller: AbortController | null = null;
      let timer: ReturnType<typeof setTimeout> | null = null;
      let stopped = false;

      const connect = async () => {
        controller = new AbortController();
        try {
          const res = await fetch(`${environment.apiUrl}${path}`, {
            headers: { Accept: 'text/event-stream', Authorization: `Bearer ${localStorage.getItem('token') ?? ''}` },
            signal: controller.signal,
          });
          if (!res.ok || !res.body) throw new Error(`HTTP ${res.status}`);
          this.zone.run(() => onStatus?.(true));
          const reader = res.body.pipeThrough(new TextDecoderStream()).getReader();
          let buffer = '';
          for (;;) {
            const { value, done } = await reader.read();
            if (done) break;
            buffer += value;
            let sep: number;
            while ((sep = buffer.search(/\r?\n\r?\n/)) >= 0) {
              const block = buffer.slice(0, sep);
              buffer = buffer.slice(sep).replace(/^\r?\n\r?\n/, '');
              const name = /^event:\s*(.*)$/m.exec(block)?.[1]?.trim() ?? 'message';
              const data = block.split(/\r?\n/).filter((l) => l.startsWith('data:')).map((l) => l.slice(5).trimStart()).join('\n');
              if (name === event && data) {
                this.zone.run(() => subscriber.next(JSON.parse(data) as T));
              }
            }
          }
        } catch {
          /* coupure ou refus : on réessaie plus bas */
        }
        if (!stopped) {
          this.zone.run(() => onStatus?.(false));
          timer = setTimeout(connect, retryMs);
        }
      };

      this.zone.runOutsideAngular(() => connect());
      return () => {
        stopped = true;
        if (timer) clearTimeout(timer);
        controller?.abort();
      };
    });
  }
}
