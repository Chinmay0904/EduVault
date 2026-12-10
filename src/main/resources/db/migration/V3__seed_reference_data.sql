-- ---------------------------------------------------------------------------
-- V3: reference data (departments and their programs).
-- ---------------------------------------------------------------------------

INSERT INTO departments (department_code, department_name) VALUES
    ('CS', 'Computer Science'),
    ('EN', 'Electrical Engineering'),
    ('ME', 'Mechanical Engineering'),
    ('CE', 'Civil Engineering'),
    ('BA', 'Business Administration'),
    ('EC', 'Economics'),
    ('PS', 'Psychology'),
    ('BI', 'Biotechnology'),
    ('MA', 'Mathematics'),
    ('AR', 'Architecture');

INSERT INTO programs (department_id, program_code, program_name, duration_years)
SELECT d.id, v.program_code, v.program_name, v.duration_years
FROM (VALUES
    ('CS', 'BSCS', 'BSc Computer Science', 4),
    ('CS', 'BSSE', 'BSc Software Engineering', 4),
    ('CS', 'MSDS', 'MSc Data Science', 2),
    ('EN', 'BSEE', 'BSc Electrical Engineering', 4),
    ('EN', 'BECE', 'BSc Electronics Engineering', 4),
    ('ME', 'BME',  'BSc Mechanical Engineering', 4),
    ('ME', 'BAUT', 'BSc Automotive Engineering', 4),
    ('CE', 'BCE',  'BSc Civil Engineering', 4),
    ('CE', 'BEM',  'BSc Environmental Engineering', 4),
    ('BA', 'BBA',  'Bachelor of Business Administration', 4),
    ('BA', 'BAF',  'BSc Accounting and Finance', 4),
    ('EC', 'BEC',  'BSc Economics', 3),
    ('PS', 'BPS',  'BSc Psychology', 3),
    ('PS', 'MCP',  'MSc Clinical Psychology', 2),
    ('BI', 'BBT',  'BSc Biotechnology', 4),
    ('BI', 'BMB',  'BSc Molecular Biology', 4),
    ('MA', 'BSM',  'BSc Mathematics', 3),
    ('MA', 'BSTA', 'BSc Statistics', 3),
    ('AR', 'BAR',  'Bachelor of Architecture', 5),
    ('AR', 'BURP', 'BSc Urban and Regional Planning', 4)
) AS v (department_code, program_code, program_name, duration_years)
JOIN departments d ON d.department_code = v.department_code;
