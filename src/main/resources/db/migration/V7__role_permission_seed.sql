INSERT INTO permissions (id, code, description) VALUES
    (gen_random_uuid(), 'users.manage', 'Administrar cuentas'),
    (gen_random_uuid(), 'roles.assign', 'Asignar roles'),
    (gen_random_uuid(), 'students.manage', 'Administrar fichas de alumnos'),
    (gen_random_uuid(), 'groups.manage', 'Administrar grupos'),
    (gen_random_uuid(), 'enrollments.manage', 'Administrar matrículas'),
    (gen_random_uuid(), 'schedule.manage', 'Administrar calendario'),
    (gen_random_uuid(), 'attendance.manage', 'Registrar asistencia y excepciones'),
    (gen_random_uuid(), 'billing.manage', 'Emitir liquidaciones y registrar pagos'),
    (gen_random_uuid(), 'reports.read', 'Consultar reportes'),
    (gen_random_uuid(), 'portal.read', 'Consultar el portal propio'),
    (gen_random_uuid(), 'participation.cancel.own', 'Cancelar la participación propia'),
    (gen_random_uuid(), 'change_requests.create.own', 'Crear solicitudes propias');

INSERT INTO roles (id, code, description) VALUES
    (gen_random_uuid(), 'ADMIN', 'Administración de cuentas y roles'),
    (gen_random_uuid(), 'TEACHER', 'Gestión de enseñanza, agenda y cobros propios'),
    (gen_random_uuid(), 'STUDENT', 'Consulta y acciones del propio alumno');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON (
    (r.code = 'ADMIN')
    OR (r.code = 'TEACHER' AND p.code IN (
        'students.manage', 'groups.manage', 'enrollments.manage', 'schedule.manage',
        'attendance.manage', 'billing.manage', 'reports.read', 'portal.read'
    ))
    OR (r.code = 'STUDENT' AND p.code IN (
        'portal.read', 'participation.cancel.own', 'change_requests.create.own'
    ))
);
