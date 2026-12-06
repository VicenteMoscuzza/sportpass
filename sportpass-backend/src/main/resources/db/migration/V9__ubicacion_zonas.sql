-- Dónde está cada zona dentro del estadio, para dibujar el mapa al elegir entradas.
-- La cancha se dibuja vertical: los arcos quedan al norte y al sur.
--   NORTE / SUR   cabecera detrás de un arco
--   CABECERAS     las dos cabeceras (zona repartida detrás de ambos arcos)
--   OESTE / ESTE  laterales, a lo largo de la cancha
--   PALCOS        palcos sobre el lateral oeste
ALTER TABLE zonas ADD COLUMN ubicacion VARCHAR(20);

ALTER TABLE zonas ADD CONSTRAINT chk_zonas_ubicacion
    CHECK (ubicacion IS NULL OR ubicacion IN ('NORTE', 'SUR', 'CABECERAS', 'OESTE', 'ESTE', 'PALCOS'));

-- Estadio Olímpico del Norte
UPDATE zonas SET ubicacion = 'OESTE'  WHERE estadio_id = 1 AND nombre = 'Platea Preferencial';
UPDATE zonas SET ubicacion = 'ESTE'   WHERE estadio_id = 1 AND nombre = 'Platea Lateral';
UPDATE zonas SET ubicacion = 'NORTE'  WHERE estadio_id = 1 AND nombre = 'Popular Norte';
UPDATE zonas SET ubicacion = 'SUR'    WHERE estadio_id = 1 AND nombre = 'Popular Sur';
UPDATE zonas SET ubicacion = 'PALCOS' WHERE estadio_id = 1 AND nombre = 'Palcos VIP';

-- Estadio La Fortaleza
UPDATE zonas SET ubicacion = 'OESTE'     WHERE estadio_id = 2 AND nombre = 'Platea Baja';
UPDATE zonas SET ubicacion = 'ESTE'      WHERE estadio_id = 2 AND nombre = 'Platea Alta';
UPDATE zonas SET ubicacion = 'CABECERAS' WHERE estadio_id = 2 AND nombre = 'Popular';
UPDATE zonas SET ubicacion = 'PALCOS'    WHERE estadio_id = 2 AND nombre = 'Palcos VIP';

-- Estadio Ciudad del Sur
UPDATE zonas SET ubicacion = 'OESTE'  WHERE estadio_id = 3 AND nombre = 'Platea';
UPDATE zonas SET ubicacion = 'NORTE'  WHERE estadio_id = 3 AND nombre = 'Popular Local';
UPDATE zonas SET ubicacion = 'SUR'    WHERE estadio_id = 3 AND nombre = 'Popular Visitante';
UPDATE zonas SET ubicacion = 'PALCOS' WHERE estadio_id = 3 AND nombre = 'Palcos VIP';

-- Estadio El Coloso
UPDATE zonas SET ubicacion = 'OESTE'  WHERE estadio_id = 4 AND nombre = 'Platea';
UPDATE zonas SET ubicacion = 'NORTE'  WHERE estadio_id = 4 AND nombre = 'Popular Local';
UPDATE zonas SET ubicacion = 'SUR'    WHERE estadio_id = 4 AND nombre = 'Popular Visitante';
UPDATE zonas SET ubicacion = 'PALCOS' WHERE estadio_id = 4 AND nombre = 'Palcos VIP';
