INSERT IGNORE INTO app_role(id, code, name) VALUES
 (1,'STUDENT','学生'),(2,'TECHNICIAN','维修人员'),(3,'DORM_ADMIN','宿舍管理员');
INSERT IGNORE INTO app_permission(code, description) VALUES
 ('repair:create','提交报修'),('repair:read:own','查看本人报修'),
 ('repair:review','审核报修'),('work-order:assign','派发工单'),
 ('work-order:read:assigned','查看分配给自己的工单'),
 ('work-order:update','更新维修进度'),('repair:confirm','确认维修结果'),
 ('repair:feedback','提交维修评价');
INSERT IGNORE INTO role_permission(role_id,permission_id)
 SELECT r.id,p.id FROM app_role r JOIN app_permission p ON
 (r.code='STUDENT' AND p.code IN ('repair:create','repair:read:own','repair:confirm','repair:feedback'))
 OR (r.code='TECHNICIAN' AND p.code IN ('work-order:read:assigned','work-order:update'))
 OR (r.code='DORM_ADMIN' AND p.code IN ('repair:review','work-order:assign'));
