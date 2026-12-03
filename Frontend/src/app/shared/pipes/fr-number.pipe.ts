import { Pipe, PipeTransform } from '@angular/core';

const FORMAT = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 1 });

/** Nombre au format francais : 3240 -> « 3 240 », 2.1 -> « 2,1 ». */
@Pipe({ name: 'frNumber' })
export class FrNumberPipe implements PipeTransform {
  transform(value: number | null | undefined): string {
    return value == null ? '—' : FORMAT.format(value);
  }
}

export function formatFrNumber(value: number): string {
  return FORMAT.format(value);
}
