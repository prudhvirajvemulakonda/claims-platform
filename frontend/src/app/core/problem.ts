import { HttpErrorResponse } from '@angular/common/http';

/** The message to show for a failed call: the problem+json detail (and field errors) from the backend. */
export function problemMessage(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    const body = err.error;
    if (body && typeof body === 'object') {
      const detail: string | undefined = body.detail ?? body.title;
      const errors: string = Array.isArray(body.errors) ? body.errors.join('; ') : '';
      const text = [detail, errors].filter(Boolean).join(': ');
      if (text) {
        return text;
      }
    }
    return err.status === 0 ? 'Cannot reach the server.' : `Request failed (${err.status}).`;
  }
  return 'Something went wrong.';
}
