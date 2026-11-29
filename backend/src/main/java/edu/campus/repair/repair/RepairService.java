package edu.campus.repair.repair;

import edu.campus.repair.auth.AppUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.Map;

@Service
public class RepairService {
    private final JdbcTemplate jdbc;
    public RepairService(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    public long create(AppUser student, RepairDtos.CreateRequest req) {
        if (!java.util.Set.of("NORMAL","URGENT").contains(req.urgency()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"紧急程度无效");
        jdbc.update("INSERT INTO repair_request(student_id,building,room,category,description,urgency) VALUES(?,?,?,?,?,?)",
            student.id(),req.building(),req.room(),req.category(),req.description(),req.urgency());
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
    }

    public Map<String,Object> page(AppUser user, String status, int page, int size) {
        int safePage=Math.max(0,page), safeSize=Math.min(Math.max(1,size),100), offset=safePage*safeSize;
        boolean admin=hasRole(user.id(),"DORM_ADMIN");
        String scope=admin ? "" : " AND student_id=?";
        String statusSql=(status==null || status.isBlank()) ? "" : " AND status=?";
        String sql="SELECT id,student_id,building,room,category,description,urgency,status,admin_note,created_at,updated_at FROM repair_request WHERE 1=1"+scope+statusSql+" ORDER BY created_at DESC LIMIT ? OFFSET ?";
        Object[] args;
        if(admin && statusSql.isEmpty()) args=new Object[]{safeSize,offset};
        else if(admin) args=new Object[]{status,safeSize,offset};
        else if(statusSql.isEmpty()) args=new Object[]{user.id(),safeSize,offset};
        else args=new Object[]{user.id(),status,safeSize,offset};
        var rows=jdbc.queryForList(sql,args);
        String countSql="SELECT COUNT(*) FROM repair_request WHERE 1=1"+scope+statusSql;
        Long total;
        if(admin && statusSql.isEmpty()) total=jdbc.queryForObject(countSql,Long.class);
        else if(admin) total=jdbc.queryForObject(countSql,Long.class,status);
        else if(statusSql.isEmpty()) total=jdbc.queryForObject(countSql,Long.class,user.id());
        else total=jdbc.queryForObject(countSql,Long.class,user.id(),status);
        return Map.of("items",rows,"page",safePage,"size",safeSize,"total",total==null?0:total);
    }

    public void review(long id, RepairDtos.ReviewRequest req) {
        if (!"APPROVE".equals(req.decision()) && !"REJECT".equals(req.decision()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"审核决定无效");
        int updated=jdbc.update("UPDATE repair_request SET status=?,admin_note=? WHERE id=? AND status='PENDING'",
            "APPROVE".equals(req.decision())?"APPROVED":"REJECTED",req.note(),id);
        if(updated==0) throw new ResponseStatusException(HttpStatus.CONFLICT,"报修单不存在或已审核");
    }

    public void assign(long requestId, RepairDtos.AssignRequest req) {
        Integer technician=jdbc.queryForObject("SELECT COUNT(*) FROM user_role ur JOIN app_role r ON r.id=ur.role_id WHERE ur.user_id=? AND r.code='TECHNICIAN'",Integer.class,req.technicianId());
        if(technician==null || technician==0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"指定账号不是维修人员");
        int approved=jdbc.update("INSERT INTO work_order(request_id,technician_id,status) SELECT id,?, 'ASSIGNED' FROM repair_request WHERE id=? AND status='APPROVED'",req.technicianId(),requestId);
        if(approved==0) throw new ResponseStatusException(HttpStatus.CONFLICT,"报修单尚未审核通过或已派单");
        jdbc.update("UPDATE repair_request SET status='ASSIGNED' WHERE id=?",requestId);
    }

    public void progress(AppUser technician,long orderId,RepairDtos.ProgressRequest req) {
        if(!java.util.Set.of("ACCEPTED","IN_PROGRESS","COMPLETED").contains(req.status()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"工单状态无效");
        var orders=jdbc.query("SELECT status FROM work_order WHERE id=? AND technician_id=?",
            (rs,row)->rs.getString(1),orderId,technician.id());
        if(orders.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"未找到分配给你的工单");
        String old=orders.get(0);
        boolean allowed=("ASSIGNED".equals(old)&&"ACCEPTED".equals(req.status())) ||
            ("ACCEPTED".equals(old)&&"IN_PROGRESS".equals(req.status())) ||
            ("IN_PROGRESS".equals(old)&&"COMPLETED".equals(req.status()));
        if(!allowed) throw new ResponseStatusException(HttpStatus.CONFLICT,"不允许该状态流转");
        if("COMPLETED".equals(req.status()) && (req.result()==null || req.result().isBlank()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"完成工单时请填写维修结果");
        jdbc.update("UPDATE work_order SET status=?,repair_result=?,accepted_at=CASE WHEN ?='ACCEPTED' THEN CURRENT_TIMESTAMP ELSE accepted_at END,completed_at=CASE WHEN ?='COMPLETED' THEN CURRENT_TIMESTAMP ELSE completed_at END WHERE id=?",
            req.status(),req.result(),req.status(),req.status(),orderId);
        jdbc.update("UPDATE repair_request SET status=? WHERE id=(SELECT request_id FROM work_order WHERE id=?)",
            "COMPLETED".equals(req.status())?"AWAITING_CONFIRMATION":req.status(),orderId);
    }

    public void confirm(AppUser student,long requestId) {
        int n=jdbc.update("UPDATE repair_request SET status='CLOSED' WHERE id=? AND student_id=? AND status='AWAITING_CONFIRMATION'",requestId,student.id());
        if(n==0) throw new ResponseStatusException(HttpStatus.CONFLICT,"报修单不是待确认状态或不属于当前用户");
    }
    public void feedback(AppUser student,long requestId,RepairDtos.FeedbackRequest req) {
        int n=jdbc.update("INSERT INTO repair_feedback(request_id,student_id,rating,comment) SELECT id,?,?,? FROM repair_request WHERE id=? AND student_id=? AND status='CLOSED'",
            student.id(),req.rating(),req.comment(),requestId,student.id());
        if(n==0) throw new ResponseStatusException(HttpStatus.CONFLICT,"请在本人报修单完成后评价，且每单只能评价一次");
    }
    public java.util.List<Map<String,Object>> myWorkOrders(long technicianId) {
        return jdbc.queryForList("SELECT w.id AS workOrderId,w.status AS workOrderStatus,w.repair_result,r.id AS requestId,r.building,r.room,r.category,r.description,r.urgency FROM work_order w JOIN repair_request r ON r.id=w.request_id WHERE w.technician_id=? ORDER BY w.created_at DESC",technicianId);
    }
    private boolean hasRole(long userId,String role) {
        Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM user_role ur JOIN app_role r ON r.id=ur.role_id WHERE ur.user_id=? AND r.code=?",Integer.class,userId,role);
        return n!=null && n>0;
    }
}
