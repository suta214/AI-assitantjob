-- Sources "page officielle" (lecture du texte public par l'IA, sans donnee personnelle).
-- Proposees DESACTIVEES : l'administrateur les active une par une apres verification.
-- Verifiees le 10/12/2026 : pages publiques accessibles, lecture non interdite par robots.txt.
INSERT INTO sources (id, name, type, base_url, enabled, terms_note, created_at, family, official) VALUES
 ('00000000-0000-0000-0000-000000000101', 'Emploi public Maroc - concours', 'PAGE',
  'https://www.emploi-public.ma/fr/concours-liste', FALSE,
  'Portail officiel de l''emploi public au Maroc. Page publique, lecture autorisee par robots.txt (10/12/2026). Relue au plus deux fois par jour ; renvoyer vers l''annonce officielle.',
  CURRENT_TIMESTAMP, 'JOB', TRUE),
 ('00000000-0000-0000-0000-000000000102', 'ANAPEC - offres d''emploi', 'PAGE',
  'https://anapec.ma/chercheurs/offres', FALSE,
  'Agence nationale marocaine pour l''emploi. Page publique, robots.txt sans restriction (10/12/2026). Candidature via le site ANAPEC : l''envoi automatique ne s''applique pas.',
  CURRENT_TIMESTAMP, 'JOB', TRUE),
 ('00000000-0000-0000-0000-000000000103', 'EURAXESS - postes de recherche et doctorats', 'PAGE',
  'https://euraxess.ec.europa.eu/jobs/search', FALSE,
  'Portail de la Commission europeenne (doctorats, postdocs, recherche). Page publique, lecture autorisee par robots.txt (10/12/2026).',
  CURRENT_TIMESTAMP, 'JOB', TRUE),
 ('00000000-0000-0000-0000-000000000104', 'Erasmus Mundus - catalogue des masters', 'PAGE',
  'https://www.eacea.ec.europa.eu/scholarships/erasmus-mundus-catalogue_en', FALSE,
  'Catalogue officiel de l''agence europeenne EACEA (masters conjoints avec bourses). Page publique, lecture autorisee par robots.txt (10/12/2026). Dates limites a verifier sur le site de chaque master.',
  CURRENT_TIMESTAMP, 'ACADEMIC', TRUE),
 ('00000000-0000-0000-0000-000000000105', 'Campus France - bourses pour etudiants etrangers', 'PAGE',
  'https://www.campusfrance.org/fr/bourses-etudiants-etrangers', FALSE,
  'Agence francaise officielle. Page publique, lecture autorisee par robots.txt (10/12/2026). Conditions d''eligibilite a verifier sur la page de chaque bourse.',
  CURRENT_TIMESTAMP, 'SCHOLARSHIP', TRUE);

