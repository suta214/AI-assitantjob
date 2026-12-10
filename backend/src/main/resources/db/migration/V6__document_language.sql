-- Langue d'un document (surtout les CV : fr, en, de, es, it, ar...), detectee a l'import et modifiable.
-- Sert a choisir automatiquement le CV dans la langue de l'offre.
ALTER TABLE documents ADD COLUMN language VARCHAR(5);
