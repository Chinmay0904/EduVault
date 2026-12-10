-- ---------------------------------------------------------------------------
-- V7: one engineering degree and four engineering courses.
--
-- The BSc/MSc rows inserted by the historical V3/V5 migrations are removed
-- here instead of editing applied migrations. Existing students are moved to
-- the closest remaining course before the old reference rows are deleted, so
-- no student record is lost.
-- ---------------------------------------------------------------------------

INSERT INTO departments (department_code, department_name)
VALUES ('BE', 'Bachelor of Engineering (B.E.) / B.Tech')
ON CONFLICT (department_code) DO UPDATE
SET department_name = EXCLUDED.department_name;

INSERT INTO programs (department_id, program_code, program_name, duration_years, active)
SELECT d.id, v.program_code, v.program_name, 4, TRUE
FROM (VALUES
    ('BECMP',  'Computer Engineering'),
    ('BEAIDS', 'AI & DS Engineering'),
    ('BEIT',   'IT Engineering'),
    ('BEEXTC', 'EXTC Engineering')
) AS v (program_code, program_name)
CROSS JOIN departments d
WHERE d.department_code = 'BE'
ON CONFLICT (program_code) DO UPDATE
SET department_id = EXCLUDED.department_id,
    program_name  = EXCLUDED.program_name,
    duration_years = EXCLUDED.duration_years,
    active        = TRUE;

-- Map every historical course to one of the four courses that remain.
WITH mapping (old_code, new_code) AS (
    VALUES
        ('BSCS',  'BECMP'),
        ('BSSE',  'BECMP'),
        ('MSDS',  'BECMP'),
        ('BSEE',  'BEEXTC'),
        ('BECE',  'BEEXTC'),
        ('BME',   'BECMP'),
        ('BAUT',  'BECMP'),
        ('BCE',   'BECMP'),
        ('BEM',   'BECMP'),
        ('BBA',   'BECMP'),
        ('BAF',   'BECMP'),
        ('BEC',   'BECMP'),
        ('BPS',   'BECMP'),
        ('MCP',   'BECMP'),
        ('BBT',   'BECMP'),
        ('BMB',   'BECMP'),
        ('BSM',   'BECMP'),
        ('BSTA',  'BECMP'),
        ('BAR',   'BECMP'),
        ('BURP',  'BECMP'),
        ('UNDECL','BECMP')
)
UPDATE students s
SET program_id = remaining.id
FROM programs old_program
JOIN mapping m ON m.old_code = old_program.program_code
JOIN programs remaining ON remaining.program_code = m.new_code
WHERE s.program_id = old_program.id;

-- Catch any custom/legacy course that was not in the mapping above.
UPDATE students s
SET program_id = default_program.id
FROM programs default_program
WHERE default_program.program_code = 'BECMP'
  AND EXISTS (
      SELECT 1
      FROM programs p
      JOIN departments d ON d.id = p.department_id
      WHERE p.id = s.program_id
        AND d.department_code <> 'BE'
  );

DELETE FROM programs
WHERE program_code NOT IN ('BECMP', 'BEAIDS', 'BEIT', 'BEEXTC');

DELETE FROM departments
WHERE department_code <> 'BE';
