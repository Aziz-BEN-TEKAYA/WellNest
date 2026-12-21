package tn.esprit.ms5.service;

import java.time.LocalDateTime;

import tn.esprit.ms5.exception.BadRequestException;

/**
 * Periode de recherche [from, to[ (fin exclue). Une borne absente est remplacee par une borne tres
 * large, ce qui evite les parametres null dans les requetes. Une periode inversee est refusee (400).
 */
record DateRange(LocalDateTime from, LocalDateTime to) {

    private static final LocalDateTime EARLIEST = LocalDateTime.of(1900, 1, 1, 0, 0);
    private static final LocalDateTime LATEST = LocalDateTime.of(2200, 1, 1, 0, 0);

    static DateRange of(LocalDateTime from, LocalDateTime to) {
        LocalDateTime start = from == null ? EARLIEST : from;
        LocalDateTime end = to == null ? LATEST : to;
        if (!end.isAfter(start)) {
            throw new BadRequestException("La fin de la periode doit etre apres son debut");
        }
        return new DateRange(start, end);
    }
}