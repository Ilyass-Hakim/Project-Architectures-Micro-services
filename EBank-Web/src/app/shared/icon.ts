import { Component, computed, input } from '@angular/core';

const paths: Record<string, string> = {
  home: 'M3 4a1 1 0 0 1 1-1h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1z M14 4q0-1 1-1h5q1 0 1 1v5q0 1-1 1h-5q-1 0-1-1z M3 15q0-1 1-1h5q1 0 1 1v5q0 1-1 1H4q-1 0-1-1z M14 15q0-1 1-1h5q1 0 1 1v5q0 1-1 1h-5q-1 0-1-1z',
  bank: 'M2 9h20L12 3 2 9zm3 3v6m5-6v6m4-6v6m5-6v6M2 21h20',
  wallet: 'M20 8V7a2 2 0 0 0-2-2H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H5a2 2 0 0 1-2-2V7m18 5h-4a2 2 0 1 0 0 4h4',
  file: 'M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zm0 0v6h6M8 12h8m-8 4h6',
  loan: 'M2 14h3v7H2zm3 1 4-3h5q3 0 2 3l-4 1m4-1 4-2q3-.5 2 2l-7 5H5M15 6a4 4 0 1 1-8 0 4 4 0 1 1 8 0Z',
  send: 'm21 3-7 18-4-7-7-4 18-7Zm0 0L10 14',
  user: 'M16 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0ZM4 21v-2q0-5 8-5t8 5v2',
  users: 'M13 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0ZM2 20v-1q0-5 7-5t7 5v1m1-16q6 4 0 8m2 3q4 1 3 5',
  logout: 'M10 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h5m6-14 5 5-5 5m5-5H9',
  chev: 'm6 9 6 6 6-6',
  next: 'm9 6 6 6-6 6',
  menu: 'M3 6h18M3 12h18M3 18h18',
  x: 'm6 6 12 12M18 6 6 18',
  eye: 'M2 12Q12-4 22 12 12 28 2 12ZM15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0',
  hidden: 'M2 2l20 20M9 5q8-2 13 7l-3 4M5 7l-3 5q6 10 14 6M10 10q-3 5 4 4',
  down: 'M19 5 5 19M5 7v12h12',
  up: 'M5 19 19 5M7 5h12v12',
  plus: 'M12 5v14M5 12h14',
  pig: 'M5 9q2-4 8-3l4-2v4l3 3h2v5l-3 1-1 4h-3l-1-2H9l-1 2H5l-1-5q-2-4 1-7ZM4 12q-4 0-2-4m7 1h3m4 3h.2',
  filter: 'M3 7h4m4 0h10M3 17h10m4 0h4M7 7a2 2 0 1 0 4 0 2 2 0 1 0-4 0Zm6 10a2 2 0 1 0 4 0 2 2 0 1 0-4 0Z',
  clock: 'M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM12 7v5l4 2',
  calendar: 'M3 5h18v16H3zM7 3v4m10-4v4M3 10h18',
  refresh: 'M20 10a8 8 0 0 0-14-4L3 9m0-5v5h5m-4 5a8 8 0 0 0 14 4l3-3m0 5v-5h-5',
  check: 'm4 12 5 5L20 6',
  alert: 'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0ZM12 7v6m0 4h.1',
  bars: 'M5 20v-7m7 7V4m7 16V9',
  list: 'M8 6h13M8 12h13M8 18h13M3 6h.1M3 12h.1M3 18h.1',
  print: 'M6 9V3h12v6M6 17H3V9h18v8h-3m-12-3h12v7H6z',
  download: 'M12 3v12m-5-5 5 5 5-5M4 19h16',
  transfer: 'M4 8h15m-4-4 4 4-4 4M20 16H5m4-4-4 4 4 4',
  screen: 'M2 4h20v13H2zM8 21h8m-4-4v4',
  moon: 'M20.8 14A9 9 0 0 1 10 3.2a9 9 0 1 0 10.8 10.8Z',
  sun: 'M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0Zm-4-10v2m0 16v2M2 12h2m16 0h2M4.93 4.93l1.42 1.42m11.3 11.3 1.42 1.42m0-14.14-1.42 1.42M6.35 17.65l-1.42 1.42'
};

@Component({
  selector: 'svg[i]',
  host: {
    class: 'i',
    'aria-hidden': 'true',
    viewBox: '0 0 24 24',
    fill: 'none',
    stroke: 'currentColor',
    'stroke-width': '1.8',
    'stroke-linecap': 'round',
    'stroke-linejoin': 'round',
    '[attr.width]': 'size()',
    '[attr.height]': 'size()'
  },
  template: `<svg:path [attr.d]="path()" />`
})
export class Icon {
  readonly i = input.required<string>();
  readonly size = input(19);
  protected readonly path = computed(() => paths[this.i()] ?? '');
}
