package com.incidentresolution.operations;
import com.fasterxml.jackson.databind.*;
import com.incidentresolution.common.model.PageResponse;
import com.incidentresolution.common.error.DomainException;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
@Service
public class OperationsService {
    private final JdbcTemplate jdbc;private final ObjectMapper json;
    public OperationsService(JdbcTemplate jdbc,ObjectMapper json){this.jdbc=jdbc;this.json=json;}
    private static final String INCIDENTS="""
        select i.source,i.id,i.incident_number as "incidentNumber",i.title,i.severity,i.status,s.name as service,i.environment,
        i.detected_at as "detectedAt",i.resolved_at as "resolvedAt",coalesce(u.full_name,i.assigned_team) as "assignedTo",r.confidence_score as confidence
        from incidents i left join services s on s.id=i.affected_service_id left join users u on u.id=i.assigned_user_id
        left join lateral(select confidence_score from rca_reports where incident_id=i.id order by generated_at desc limit 1) r on true
        """;
    public PageResponse<JsonNode> incidents(int page,int size,String search,String severity,String status,String environment,boolean active,String sort,String direction) {
        String column=Map.of("detectedAt","i.detected_at","incidentNumber","i.incident_number","title","i.title","severity","case i.severity when 'CRITICAL' then 4 when 'HIGH' then 3 when 'MEDIUM' then 2 else 1 end","status","i.status","confidence","r.confidence_score").get(sort);
        if(column==null||!Set.of("asc","desc").contains(direction))throw DomainException.invalid("Invalid sort");
        String where=" where (?='' or concat_ws(' ',i.incident_number,i.title,s.name) ilike ?) and (?='' or i.severity=?) and (?='' or i.status=?) and (?='' or i.environment=?)"+(active?" and i.status not in ('RESOLVED','CLOSED')":"");
        return page(INCIDENTS+where,List.of(search,"%"+search+"%",severity,severity,status,status,environment,environment),column+" "+direction+" nulls last,i.id",page,size);
    }
    public PageResponse<JsonNode> approvals(int page,int size) {
        return page("""
            select a.id,a.incident_id as "incidentId",i.incident_number as "incidentNumber",p.title,p.risk_level as "riskLevel",p.description as reason,
            a.requested_at as "requestedAt",r.confidence_score as confidence,coalesce(p.approval_policy_snapshot->>'source','AI') as source,
            coalesce((select jsonb_agg(jsonb_build_object('actionType',s.action_type,'parameters',s.parameters,'rollback',s.rollback_parameters) order by s.step_order) from remediation_steps s where s.remediation_plan_id=p.id),'[]') as steps
            from approval_requests a join incidents i on i.id=a.incident_id join remediation_plans p on p.id=a.remediation_plan_id
            left join lateral(select confidence_score from rca_reports where incident_id=i.id order by generated_at desc limit 1)r on true where a.status='PENDING'
            """,List.of(),"a.requested_at desc,a.id",page,size);
    }
    public PageResponse<JsonNode> runbooks(int page,int size,String search,String status) {
        return page("""
            select d.id,d.incident_id as "incidentId",i.title,s.name as service,d.status,d.provider as "generatedBy",d.created_at as "createdAt",d.updated_at as "updatedAt",d.content,d.review_comments as "reviewComments"
            from ai_documents d join incidents i on i.id=d.incident_id left join services s on s.id=i.affected_service_id
            where d.kind='RUNBOOK' and (?='' or concat_ws(' ',i.title,s.name) ilike ?) and (?='' or d.status=?)
            """,List.of(search,"%"+search+"%",status,status),"d.created_at desc,d.id",page,size);
    }
    public PageResponse<JsonNode> audit(int page,int size,String search,String action,String entity,String from,String to) {
        List<Object> args=new ArrayList<>(List.of(search,"%"+search+"%",action,action,entity,entity));
        String sql="select id,timestamp,actor_service as actor,action,entity_type as \"entityType\",entity_id as \"entityId\",correlation_id as \"correlationId\",metadata from audit_entries where (?='' or concat_ws(' ',actor_service,action,entity_id,correlation_id) ilike ?) and (?='' or action=?) and (?='' or entity_type=?)";
        try {if(!from.isBlank()){args.add(java.time.OffsetDateTime.parse(from));sql+=" and timestamp>=?";}if(!to.isBlank()){args.add(java.time.OffsetDateTime.parse(to));sql+=" and timestamp<=?";}}catch(Exception e){throw DomainException.invalid("Dates must be ISO-8601 timestamps");}
        return page(sql,args,"timestamp desc,id",page,size);
    }
    public Map<String,Object> dashboard() {
        Map<String,Object> result=new LinkedHashMap<>(jdbc.queryForMap("""
            select count(*) filter(where status not in('RESOLVED','CLOSED')) as "activeIncidents",
            count(*) filter(where severity='CRITICAL' and status not in('RESOLVED','CLOSED')) as "criticalIncidents",
            count(*) filter(where resolved_at>=(date_trunc('day',now() at time zone 'UTC') at time zone 'UTC')) as "resolvedToday",
            avg(extract(epoch from resolved_at-detected_at)) filter(where resolved_at is not null) as "mttrSeconds" from incidents
            """));
        result.put("aiCompleted",jdbc.queryForObject("select count(*) from analysis_jobs where status='SUCCEEDED'",Long.class));
        result.put("pendingApprovals",jdbc.queryForObject("select count(*) from approval_requests where status='PENDING'",Long.class));
        result.put("remediationSuccessRate",jdbc.queryForObject("select 100.0*count(*) filter(where status='SUCCEEDED')/nullif(count(*),0) from execution_records where status in('SUCCEEDED','FAILED','ROLLED_BACK')",Double.class));
        result.put("bySeverity",jdbc.queryForList("select severity as label,count(*) as count from incidents group by severity order by count desc"));
        result.put("byStatus",jdbc.queryForList("select status as label,count(*) as count from incidents group by status order by count desc"));
        result.put("confidenceDistribution",jdbc.queryForList("select case when confidence_score>=.8 then 'HIGH' when confidence_score>=.5 then 'MEDIUM' else 'LOW' end as label,count(*) as count from rca_reports where confidence_score is not null group by 1"));
        result.put("recentIncidents",incidents(0,5,"","","","",false,"detectedAt","desc").content());
        result.put("recentAnalyses",rows("select row_to_json(q)::text from(select r.id,r.incident_id as \"incidentId\",i.incident_number as \"incidentNumber\",r.summary,r.confidence_score as confidence,r.generated_at as \"generatedAt\" from rca_reports r join incidents i on i.id=r.incident_id order by r.generated_at desc limit 5)q",List.of()));
        result.put("scope","All stored incidents; UTC day boundary. Remediation includes dry-run executions; confidence is model-reported.");return result;
    }
    private PageResponse<JsonNode> page(String sql,List<Object> args,String order,int page,int size) {
        long total=jdbc.queryForObject("select count(*) from("+sql+")q",Long.class,args.toArray());var params=new ArrayList<>(args);params.add(size);params.add((long)page*size);
        var rows=rows("select row_to_json(q)::text from("+sql+" order by "+order+" limit ? offset ?)q",params);
        return new PageResponse<>(rows,page,size,total,(int)((total+size-1)/size));
    }
    private List<JsonNode> rows(String sql,List<Object> args){return jdbc.queryForList(sql,String.class,args.toArray()).stream().map(v->{try{return json.readTree(v);}catch(Exception e){throw new IllegalStateException(e);}}).toList();}
}
