-- =============================================
-- PRÓXIMOS EVENTOS (Fechas 14 a 19 - Liga Nacional)
-- Las fechas se calculan desde el momento en que corre la migración:
-- la Fecha 14 es el domingo de la semana que viene y sigue una fecha por semana.
-- Así cualquiera que levante el proyecto tiene eventos a futuro.
-- Local = estadio del primer equipo:
--   Titanes FC (1), Cóndores AC (2), Dragones del Este (3), Lobos FC (4)
-- =============================================

WITH base AS (
    -- date_trunc('week') = lunes de esta semana; +13 días = domingo de la semana próxima
    SELECT date_trunc('week', NOW()) + INTERVAL '13 days' AS domingo
),
partidos (fecha_nro, nombre, estadio_id, hora) AS (
    VALUES
    (14, 'Titanes FC vs Lobos FC',           1, 16),
    (14, 'Cóndores AC vs Dragones del Este', 2, 19),
    (15, 'Dragones del Este vs Titanes FC',  3, 16),
    (15, 'Lobos FC vs Cóndores AC',          4, 19),
    (16, 'Titanes FC vs Cóndores AC',        1, 16),
    (16, 'Lobos FC vs Dragones del Este',    4, 19),
    (17, 'Lobos FC vs Titanes FC',           4, 16),
    (17, 'Dragones del Este vs Cóndores AC', 3, 19),
    (18, 'Titanes FC vs Dragones del Este',  1, 16),
    (18, 'Cóndores AC vs Lobos FC',          2, 19),
    (19, 'Cóndores AC vs Titanes FC',        2, 16),
    (19, 'Dragones del Este vs Lobos FC',    3, 19)
)
INSERT INTO eventos (nombre, descripcion, fecha, estado, imagen_url, estadio_id)
SELECT p.nombre,
       'Fecha ' || p.fecha_nro || ' - Liga Nacional'
           || CASE WHEN p.fecha_nro = 19 THEN ' (última fecha)' ELSE '' END,
       b.domingo + (p.fecha_nro - 14) * INTERVAL '7 days' + p.hora * INTERVAL '1 hour',
       'ACTIVO',
       NULL,
       p.estadio_id
FROM partidos p CROSS JOIN base b
ORDER BY p.fecha_nro, p.hora;

-- =============================================
-- PRECIOS Y CAPACIDAD POR ZONA
-- Zonas generales: capacidad de la zona. Palcos VIP: cantidad de asientos numerados.
-- La última fecha (19) es un 20% más cara.
-- =============================================

WITH precios (zona_id, precio) AS (
    VALUES
    -- Estadio 1 - Olímpico del Norte
    (1, 20000), (2, 17000), (3, 9000), (4, 9000), (5, 65000),
    -- Estadio 2 - La Fortaleza
    (6, 20000), (7, 17000), (8, 9000), (9, 60000),
    -- Estadio 3 - Ciudad del Sur
    (10, 15000), (11, 6500), (12, 6500), (13, 50000),
    -- Estadio 4 - El Coloso
    (14, 15000), (15, 6000), (16, 6000), (17, 48000)
)
INSERT INTO evento_zonas (evento_id, zona_id, precio, capacidad_disponible)
SELECT e.id,
       z.id,
       ROUND(pr.precio * CASE WHEN e.descripcion LIKE 'Fecha 19 %' THEN 1.2 ELSE 1 END, -2),
       CASE
           WHEN lower(z.nombre) LIKE '%vip%' OR lower(z.nombre) LIKE '%palco%'
               THEN (SELECT COUNT(*) FROM asientos a WHERE a.zona_id = z.id)
           ELSE z.capacidad
       END
FROM eventos e
JOIN zonas z    ON z.estadio_id = e.estadio_id
JOIN precios pr ON pr.zona_id = z.id
WHERE e.descripcion LIKE 'Fecha 1_ - Liga Nacional%'
  AND substring(e.descripcion FROM 'Fecha (\d+)')::int BETWEEN 14 AND 19
  AND NOT EXISTS (SELECT 1 FROM evento_zonas ez WHERE ez.evento_id = e.id);
