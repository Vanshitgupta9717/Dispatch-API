import io.javalin.Javalin;
import io.javalin.http.HttpStatus;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class Main {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm:ss").withZone(ZoneId.of("UTC"));

    // --- Enterprise Data Models ---
    public static class Incident {
        public int id;
        public String description, type, status;
        public String area, landmark, city, state; // NEW: Granular Location Data
        public int priorityLevel, requiredWorkers;
        public double latitude, longitude;

        public List<String> assignedWorkerNames = new ArrayList<>();
        public List<Integer> assignedWorkerIds = new ArrayList<>();

        public String[] workflowSteps;
        public int currentStepIndex = 0;
        public String currentAction = "Awaiting deployment...";
        public int progress = 0; 

        public String startDate = "--";
        public String completionDate = "--";
        public String deadlineTime = "--";

        public int matchingAgentsOnline = 0;

        public Incident() {} 
        public Incident(int id, String desc, String type, int reqWorkers, double lat, double lng, String area, String landmark, String city, String state) {
            this.id = id; this.description = desc; this.type = type; this.requiredWorkers = reqWorkers;
            this.latitude = lat; this.longitude = lng; 
            this.area = area; this.landmark = landmark; this.city = city; this.state = state;
            this.status = "PENDING"; this.priorityLevel = 1;

            if (type.equals("ROAD")) this.workflowSteps = new String[]{"Surveying Damage", "Clearing Debris", "Pouring Asphalt", "Roller Compaction", "Quality Inspection"};
            else if (type.equals("ELECTRICITY")) this.workflowSteps = new String[]{"Isolating Grid", "Diagnosing Fault", "Replacing Hardware", "Voltage Testing", "Grid Restoration"};
            else if (type.equals("WATER")) this.workflowSteps = new String[]{"Shutting Mains", "Excavating", "Pipe Welding", "Pressure Testing", "Sealing"};
            else this.workflowSteps = new String[]{"Assessing", "Fixing", "Verification"};
        }
    }

    public static class Worker {
        public int id;
        public String name, skillType, city, state;
        public int skillLevel; 
        public boolean isAvailable = true, isOnShift = true; 
        public double latitude, longitude;

        public Worker(int id, String name, String skill, int level, double lat, double lng, String city, String state) {
            this.id = id; this.name = name; this.skillType = skill; this.skillLevel = level;
            this.latitude = lat; this.longitude = lng; this.city = city; this.state = state;
        }
    }

    public static class ApiResponse<T> {
        public String status, message; public T data;
        public ApiResponse(String s, String m, T d) { status = s; message = m; data = d; }
    }

    private static final Map<Integer, Incident> incidentDb = new ConcurrentHashMap<>();
    private static final Map<Integer, Worker> workerDb = new ConcurrentHashMap<>();
    private static final AtomicInteger incidentIdGenerator = new AtomicInteger(1);

    public static void main(String[] args) {

        workerDb.put(1, new Worker(1, "Rahul (Senior)", "ROAD", 5, 12.9716, 77.5946, "Bangalore", "Karnataka"));
        workerDb.put(2, new Worker(2, "Priya (Expert)", "ELECTRICITY", 4, 12.9352, 77.6245, "Bangalore", "Karnataka"));
        workerDb.put(3, new Worker(3, "Amit (Junior)", "WATER", 2, 12.9141, 77.6308, "Bangalore", "Karnataka"));
        workerDb.put(4, new Worker(4, "Karan (Mid)", "ELECTRICITY", 3, 12.9500, 77.6000, "Bangalore", "Karnataka"));
        workerDb.put(5, new Worker(5, "Neha (Senior)", "WATER", 4, 12.9200, 77.6100, "Bangalore", "Karnataka"));

        String[] skills = {"ROAD", "ELECTRICITY", "WATER"};
        String[] cities = {"Bangalore", "Mumbai", "Delhi", "Hyderabad"};
        Random random = new Random();

        for (int i = 6; i <= 958; i++) {
            Worker w = new Worker(i, "Field Agent " + i, skills[random.nextInt(skills.length)], random.nextInt(5) + 1, 
                12.0 + (random.nextDouble() * 10), 72.0 + (random.nextDouble() * 10), cities[random.nextInt(cities.length)], "State");
            w.isOnShift = random.nextDouble() > 0.15; 
            workerDb.put(i, w);
        }

        Instant past = Instant.now().minus(2, ChronoUnit.HOURS);

        // --- SEED INCIDENTS WITH AREA & LANDMARK ---
        Incident incRes1 = new Incident(incidentIdGenerator.getAndIncrement(), "Streetlight malfunction causing hazard.", "ELECTRICITY", 1, 12.9719, 77.6066, "MG Road", "Opposite Metro Pillar 45", "Bangalore", "Karnataka");
        incRes1.status = "RESOLVED"; incRes1.progress = 100; incRes1.assignedWorkerNames.add("Field Agent 84"); incRes1.currentAction = "Operation Completed & Signed Off";
        incRes1.startDate = TIME_FMT.format(past); incRes1.completionDate = TIME_FMT.format(Instant.now().minus(10, ChronoUnit.MINUTES));
        incidentDb.put(incRes1.id, incRes1);

        Incident incProg1 = new Incident(incidentIdGenerator.getAndIncrement(), "Massive Underground Main Burst.", "WATER", 2, 12.9784, 77.6408, "Indiranagar", "100ft Road Signal", "Bangalore", "Karnataka");
        incProg1.priorityLevel = 5; incProg1.status = "IN PROGRESS"; incProg1.progress = 45; incProg1.currentStepIndex = 2; incProg1.currentAction = "▶ Pipe Welding";
        incProg1.assignedWorkerNames.addAll(Arrays.asList("Amit (Junior)", "Neha (Senior)")); incProg1.assignedWorkerIds.addAll(Arrays.asList(3, 5));
        workerDb.get(3).isAvailable = false; workerDb.get(5).isAvailable = false;
        incProg1.startDate = TIME_FMT.format(Instant.now().minus(15, ChronoUnit.MINUTES)); incProg1.deadlineTime = TIME_FMT.format(Instant.now().plus(1, ChronoUnit.HOURS));
        incidentDb.put(incProg1.id, incProg1);

        Incident incPend1 = new Incident(incidentIdGenerator.getAndIncrement(), "Transformer blown, complete blackout.", "ELECTRICITY", 2, 12.9352, 77.6245, "Koramangala", "Near Block 5 Park", "Bangalore", "Karnataka");
        incPend1.priorityLevel = 5; incidentDb.put(incPend1.id, incPend1);

        Incident incPend2 = new Incident(incidentIdGenerator.getAndIncrement(), "Large sinkhole opening on Highway.", "ROAD", 3, 19.0596, 72.8295, "Bandra West", "Linking Road Junction", "Mumbai", "Maharashtra");
        incPend2.priorityLevel = 5; incidentDb.put(incPend2.id, incPend2);

        Incident incPend3 = new Incident(incidentIdGenerator.getAndIncrement(), "Residential water pipe leak.", "WATER", 1, 17.4156, 78.4347, "Banjara Hills", "Road No. 12", "Hyderabad", "Telangana");
        incPend3.priorityLevel = 2; incidentDb.put(incPend3.id, incPend3);

        // --- AUTONOMOUS WORKFLOW SIMULATION ---
        new Thread(() -> {
            Random tRand = new Random();
            while (true) {
                try {
                    Thread.sleep(1200); 

                    if (tRand.nextBoolean()) workerDb.values().stream().filter(w -> !w.isOnShift).limit(3).forEach(w -> w.isOnShift = true);
                    else workerDb.values().stream().filter(w -> w.isOnShift && w.id > 5).limit(3).forEach(w -> w.isOnShift = false);

                    for (Incident inc : incidentDb.values()) {
                        if (inc.status.equals("IN PROGRESS")) {
                            if (tRand.nextDouble() > 0.2) { 
                                inc.currentStepIndex++;
                                if (inc.currentStepIndex >= inc.workflowSteps.length) {
                                    inc.progress = 100; 
                                    inc.status = "RESOLVED";
                                    inc.currentAction = "Operation Completed & Signed Off";
                                    inc.completionDate = TIME_FMT.format(Instant.now()); 
                                    for(int wid : inc.assignedWorkerIds) {
                                        Worker w = workerDb.get(wid);
                                        if (w != null) w.isAvailable = true; 
                                    }
                                } else {
                                    inc.currentAction = "▶ " + inc.workflowSteps[inc.currentStepIndex];
                                    inc.progress = (int) (((double)inc.currentStepIndex / inc.workflowSteps.length) * 100);
                                }
                            }
                        }
                    }
                } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        }).start();

        Javalin app = Javalin.create(config -> { config.plugins.enableCors(cors -> cors.add(it -> it.anyHost())); }).start(8080);

        app.get("/", ctx -> {
            String html = "<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'><title>Deloitte Dispatch Engine</title>" +
            "<style>" +
            "body { font-family: 'Inter', system-ui, sans-serif; background: #000000; color: #FFFFFF; margin: 0; padding: 2rem; overflow-x: hidden; }" +
            ".container { max-width: 1450px; margin: auto; }" +
            ".header { border-bottom: 1px solid #222; padding-bottom: 1.5rem; margin-bottom: 2.5rem; display: flex; justify-content: space-between; align-items: flex-end; flex-wrap: wrap; gap: 1rem; }" +
            ".header h1 { color: #86BC25; margin: 0; font-size: 2.5rem; letter-spacing: -1px; }" + 
            ".pulse { display: inline-block; width: 8px; height: 8px; background-color: #86BC25; border-radius: 50%; margin-right: 8px; box-shadow: 0 0 10px #86BC25; animation: blink 1.5s infinite; }" +
            "@keyframes blink { 0% { opacity: 1; } 50% { opacity: 0.3; } 100% { opacity: 1; } }" +
            ".grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 1.5rem; margin-bottom: 2rem; }" +
            ".card { background: #111; padding: 1.5rem; border-radius: 8px; border: 1px solid #222; border-top: 3px solid #86BC25; text-align: center; }" +
            ".card h3 { margin: 0 0 0.5rem 0; color: #888; font-size: 0.75rem; text-transform: uppercase; letter-spacing: 1px; }" +
            ".card .value { font-size: 2.5rem; font-weight: 800; color: #FFF; }" +
            "table { width: 100%; border-collapse: collapse; background: #111; border-radius: 8px; overflow: hidden; table-layout: fixed; border: 1px solid #222; }" +
            "th, td { padding: 1rem; text-align: left; border-bottom: 1px solid #222; font-size: 0.85rem; vertical-align: top; }" +
            "th { background: #050505; color: #86BC25; font-weight: 600; text-transform: uppercase; font-size: 0.7rem; letter-spacing: 1.5px; }" +
            ".col-id { width: 15%; } .col-desc { width: 25%; } .col-status { width: 12%; } .col-timeline { width: 30%; } .col-action { width: 18%; }" +
            "tr:hover { background: #1a1a1a; }" +
            ".badge { padding: 0.3rem 0.6rem; border-radius: 4px; font-size: 0.65rem; font-weight: bold; letter-spacing: 0.5px; display: inline-block; }" +
            ".b-pending { background: rgba(245, 158, 11, 0.1); color: #F59E0B; border: 1px solid rgba(245, 158, 11, 0.3); }" +
            ".b-progress { background: rgba(56, 189, 248, 0.1); color: #38BDF8; border: 1px solid rgba(56, 189, 248, 0.3); }" +
            ".b-resolved { background: rgba(16, 185, 129, 0.1); color: #10B981; border: 1px solid rgba(16, 185, 129, 0.3); }" +
            ".dispatch-form { display: flex; gap: 8px; align-items: center; background: #0a0a0a; padding: 6px; border-radius: 6px; border: 1px solid #333; margin-bottom: 8px; }" +
            ".worker-input { width: 35px; background: #000; color: #fff; border: 1px solid #444; border-radius: 4px; padding: 6px 4px; text-align: center; font-weight: bold; outline: none; }" +
            ".btn-dispatch { background: #86BC25; color: #000; border: none; padding: 8px 12px; border-radius: 4px; font-weight: bold; cursor: pointer; transition: all 0.2s; flex-grow: 1; font-size: 0.75rem; }" +
            ".btn-dispatch:hover { background: #9be32d; }" +
            ".btn-share { background: #181818; color: #A0A0A0; border: 1px solid #333; padding: 6px 12px; border-radius: 4px; cursor: pointer; font-size: 0.7rem; font-weight: 600; transition: all 0.2s; text-decoration: none; display: inline-flex; align-items: center; justify-content: center; width: 100%; box-sizing: border-box; margin-top: 4px; gap: 6px; }" +
            ".btn-share:hover { background: #222; color: #38BDF8; border-color: #38BDF8; }" +
            ".btn-export { background: transparent; color: #86BC25; border: 1px solid #86BC25; padding: 8px 14px; border-radius: 20px; font-size: 0.75rem; font-weight: bold; cursor: pointer; text-decoration: none; display: inline-flex; align-items: center; transition: all 0.2s; }" +
            ".btn-export:hover { background: rgba(134, 188, 37, 0.1); }" +
            ".btn-excel { color: #10B981; border-color: #10B981; }" +
            ".btn-excel:hover { background: rgba(16, 185, 129, 0.1); }" +
            ".btn-json { color: #F59E0B; border-color: #F59E0B; }" +
            ".btn-json:hover { background: rgba(245, 158, 11, 0.1); }" +
            ".progress-bg { background: #333; border-radius: 10px; height: 6px; width: 100%; margin-top: 6px; overflow: hidden; }" +
            ".progress-fill { background: #86BC25; height: 100%; transition: width 0.3s ease; }" +
            ".timeline-text { font-size: 0.7rem; color: #999; margin-top: 4px; line-height: 1.4; }" +
            ".current-task { font-size: 0.75rem; color: #38BDF8; font-weight: bold; margin-top: 8px; animation: pulseText 1s infinite; }" +
            ".location-data { font-size: 0.7rem; color: #777; font-family: monospace; letter-spacing: 0.5px; background: #181818; padding: 2px 4px; border-radius: 3px; display: inline-block; margin-top: 4px; }" +
            "@keyframes pulseText { 0% { opacity: 1; } 50% { opacity: 0.6; } 100% { opacity: 1; } }" +
            ".toast-container { position: fixed; bottom: 30px; right: 30px; z-index: 9999; display: flex; flex-direction: column; gap: 10px; }" +
            ".toast { background: #111; border-left: 3px solid #86BC25; color: #fff; padding: 15px 20px; border-radius: 4px; border: 1px solid #333; font-size: 0.85rem; animation: slideIn 0.3s ease forwards, fadeOut 0.3s ease 4s forwards; }" +
            "@keyframes slideIn { from { opacity: 0; transform: translateX(100%); } to { opacity: 1; transform: translateX(0); } }" +
            "@keyframes fadeOut { to { opacity: 0; transform: translateX(100%); display: none; } }" +
            "</style></head><body>" +
            "<div class='container'>" +
            "<div class='header'><div><h1>Deloitte. Engine</h1><p style='color:#666; margin-top:5px;'>SaaS Command & Control Dashboard</p></div>" +
            "<div style='display:flex; gap:10px; align-items:center; flex-wrap: wrap; justify-content: flex-end;'>" +
            "<a href='/api/reports/export' class='btn-export'>📄 Download CSV File</a>" +
            "<a href='/api/reports/excel' class='btn-export btn-excel'>📊 Download Excel File</a>" +
            "<a href='/api/reports/json' class='btn-export btn-json'>💻 Download JSON Data</a>" +
            "<a href='#' id='btn-email-report' class='btn-export' style='color:#fff; border-color:#fff;'>✉️ Email Full Report</a>" +
            "<div style='background: #111; padding: 8px 16px; border-radius: 20px; border: 1px solid #333; margin-left: 10px;'><span class='pulse'></span><span style='color:#86BC25; font-weight:bold; font-size: 0.75rem;'>SYSTEM ACTIVE</span></div></div></div>" +
            "<div class='grid'>" +
            "   <div class='card'><h3>Active Incidents</h3><div class='value' id='val-total'>-</div></div>" +
            "   <div class='card'><h3>Pending Resolution</h3><div class='value' style='color:#F59E0B;' id='val-pending'>-</div></div>" +
            "   <div class='card'><h3>Agents Online</h3><div class='value' id='val-agents'>-</div></div>" +
            "   <div class='card'><h3>Resolved Today</h3><div class='value' style='color:#10B981;' id='val-resolved'>-</div></div>" +
            "</div>" +
            "<table><thead><tr><th class='col-id'>Telemetry ID & Loc</th><th class='col-desc'>Details</th><th class='col-status'>Status</th><th class='col-timeline'>Lifecycle & Timestamps</th><th class='col-action'>Action Center</th></tr></thead>" +
            "<tbody id='incidents-body'></tbody></table>" +
            "</div>" +
            "<div class='toast-container' id='toasts'></div>" +
            "<script>" +
            "function showToast(msg) { const t = document.createElement('div'); t.className = 'toast'; t.innerText = msg; document.getElementById('toasts').appendChild(t); setTimeout(() => t.remove(), 4500); }" +
            "function dispatch(id) { const workers = document.getElementById('workers-'+id).value; fetch('/api/dispatch/assign/' + id + '?workers=' + workers, {method: 'POST'}).then(r => r.json()).then(res => { if(res.status === 'success') { showToast('SUCCESS: ' + res.message); updateDashboard(); } else showToast('ERROR: ' + res.message); }); }" +
            "function updateDashboard() {" +
            "  fetch('/api/system/analytics').then(r => r.json()).then(res => {" +
            "    const d = res.data;" +
            "    document.getElementById('val-total').innerText = d.totalIncidents;" +
            "    document.getElementById('val-pending').innerText = d.pendingIncidents;" +
            "    document.getElementById('val-agents').innerText = d.workersOnShift;" +
            "    document.getElementById('val-resolved').innerText = d.resolvedIncidents;" +
            "    const subject = encodeURIComponent('Deloitte Daily Dispatch Summary');" +
            "    const body = encodeURIComponent(`System Status:\\nTotal Incidents: ${d.totalIncidents}\\nPending: ${d.pendingIncidents}\\nResolved: ${d.resolvedIncidents}\\nActive Agents: ${d.workersOnShift}\\n\\nPlease review the live dashboard for details.`);" +
            "    document.getElementById('btn-email-report').href = `mailto:?subject=${subject}&body=${body}`;" +
            "  });" +
            "  if (document.activeElement && document.activeElement.classList.contains('worker-input')) return;" + 
            "  fetch('/api/incidents').then(r => r.json()).then(res => {" +
            "    let rows = '';" +
            "    res.data.forEach(inc => {" +
            "      let badgeCls = inc.status === 'PENDING' ? 'b-pending' : (inc.status === 'RESOLVED' ? 'b-resolved' : 'b-progress');" +
            "      let btn = ''; let timeline = '';" +
            "      let agentsText = inc.assignedWorkerNames.length > 0 ? inc.assignedWorkerNames.join(', ') : 'Unassigned';" +
            "      const mailtoSub = encodeURIComponent(`Incident Update: #${inc.id} - ${inc.status}`);" +
            "      const mailtoBody = encodeURIComponent(`Incident ID: ${inc.id}\\nType: ${inc.type}\\nLocation: ${inc.area}, ${inc.city}\\nLandmark: ${inc.landmark}\\nStatus: ${inc.status}\\nDescription: ${inc.description}\\nAssigned: ${agentsText}\\nStart Time: ${inc.startDate}\\nCompletion: ${inc.completionDate}`);" +
            "      const shareBtn = `<a href='mailto:?subject=${mailtoSub}&body=${mailtoBody}' class='btn-share'><span style='font-size:1rem;'>✉</span> Email Update</a>`;" +
            "      if (inc.status === 'PENDING') {" +
            "         btn = `<div class='dispatch-form'><span style='font-size:0.65rem; color:#86BC25; font-weight:bold;'>AGENTS:</span>" +
            "                  <input type='number' id='workers-${inc.id}' class='worker-input' value='${inc.requiredWorkers}' min='1' max='10'>" +
            "                  <button class='btn-dispatch' onclick='dispatch(${inc.id})'>Dispatch</button></div> ${shareBtn}`;" +
            "         timeline = `<div class='timeline-text'><b>Logged:</b> Awaiting Assignment<br><b>Required:</b> ${inc.requiredWorkers} Agent(s)<br><span style='color:#38BDF8; font-weight:bold;'>Available in region: ${inc.matchingAgentsOnline} ${inc.type} Expert(s)</span></div>`;" +
            "      } else if (inc.status === 'IN PROGRESS') {" +
            "         btn = `${shareBtn}`;" +
            "         timeline = `<div style='font-size:0.75rem; color:#fff;'>Agents: <span style='color:#86BC25;'>${agentsText}</span></div>" +
            "                     <div class='current-task'>${inc.currentAction}</div>" +
            "                     <div class='progress-bg'><div class='progress-fill' style='width:${inc.progress}%'></div></div>" +
            "                     <div class='timeline-text'><b>Started:</b> ${inc.startDate}<br><b>SLA Deadline:</b> ${inc.deadlineTime}</div>`;" +
            "      } else {" +
            "         btn = `${shareBtn}`;" +
            "         timeline = `<div style='font-size:0.75rem; color:#888;'>Resolved by: ${agentsText}</div><div class='timeline-text' style='color:#10B981; font-weight:bold; margin-top:6px;'>${inc.currentAction}</div>" +
            "                     <div class='timeline-text'><b>Started:</b> ${inc.startDate}<br><b>Completed:</b> ${inc.completionDate}</div>`;" +
            "      }" +
            "      rows += `<tr>" +
            "        <td><strong style='color:#fff; font-size:1rem;'>#${inc.id}</strong><br><span style='color:#E5E5E5; font-size:0.8rem; font-weight:500;'>${inc.area}, ${inc.city}</span><br><span style='color:#888; font-size:0.7rem;'>📍 ${inc.landmark}</span><br><span class='location-data'>[${inc.latitude.toFixed(4)}, ${inc.longitude.toFixed(4)}]</span></td>" +
            "        <td><strong style='color:#86BC25; font-size:0.75rem;'>${inc.type}</strong> <span style='color:#ef4444; font-size:0.65rem; font-weight:bold; margin-left:5px;'>LVL ${inc.priorityLevel}</span>" +
            "        <br><span style='color:#aaa; font-size:0.75rem; display:block; margin-top:4px;'>${inc.description}</span></td>" +
            "        <td><span class='badge ${badgeCls}'>${inc.status} ${inc.status === 'IN PROGRESS' ? inc.progress + '%' : ''}</span></td>" +
            "        <td>${timeline}</td><td>${btn}</td></tr>`;" +
            "    }); document.getElementById('incidents-body').innerHTML = rows;" +
            "  });" +
            "}" +
            "updateDashboard(); setInterval(updateDashboard, 1500);" +
            "</script></body></html>";
            ctx.html(html);
        });

        // --- 1. CSV EXPORT ---
        app.get("/api/reports/export", ctx -> {
            StringBuilder csv = new StringBuilder("ID,Area,Landmark,City,Latitude,Longitude,Type,Priority,Status,Workers,Current Action,Start Date,Completion\n");
            incidentDb.values().stream().sorted(Comparator.comparingInt(i -> i.id)).forEach(i -> {
                String agents = i.assignedWorkerNames.isEmpty() ? "None" : String.join(" | ", i.assignedWorkerNames);
                csv.append(i.id).append(",\"").append(i.area).append("\",\"").append(i.landmark).append("\",").append(i.city).append(",")
                   .append(i.latitude).append(",").append(i.longitude).append(",").append(i.type).append(",")
                   .append(i.priorityLevel).append(",").append(i.status).append(",\"").append(agents).append("\",\"")
                   .append(i.currentAction).append("\",\"").append(i.startDate).append("\",\"").append(i.completionDate).append("\"\n");
            });
            ctx.header("Content-Type", "text/csv");
            ctx.header("Content-Disposition", "attachment; filename=\"deloitte_telemetry_report.csv\"");
            ctx.result(csv.toString());
        });

        // --- 2. EXCEL (.xls) EXPORT ---
        app.get("/api/reports/excel", ctx -> {
            StringBuilder xml = new StringBuilder();
            xml.append("<?xml version=\"1.0\"?>\n<?mso-application progid=\"Excel.Sheet\"?>\n");
            xml.append("<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">\n");
            xml.append(" <Worksheet ss:Name=\"Dispatch Report\">\n  <Table>\n   <Row>\n");
            String[] headers = {"ID", "Area", "Landmark", "City", "Lat", "Lng", "Type", "Priority", "Status", "Workers", "Action", "Start", "Completion"};
            for (String h : headers) xml.append("    <Cell><Data ss:Type=\"String\">").append(h).append("</Data></Cell>\n");
            xml.append("   </Row>\n");

            incidentDb.values().stream().sorted(Comparator.comparingInt(i -> i.id)).forEach(i -> {
                xml.append("   <Row>\n");
                String agents = i.assignedWorkerNames.isEmpty() ? "None" : String.join(" | ", i.assignedWorkerNames);
                xml.append("    <Cell><Data ss:Type=\"Number\">").append(i.id).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"String\">").append(i.area).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"String\">").append(i.landmark).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"String\">").append(i.city).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"Number\">").append(i.latitude).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"Number\">").append(i.longitude).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"String\">").append(i.type).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"Number\">").append(i.priorityLevel).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"String\">").append(i.status).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"String\">").append(agents).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"String\">").append(i.currentAction).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"String\">").append(i.startDate).append("</Data></Cell>\n");
                xml.append("    <Cell><Data ss:Type=\"String\">").append(i.completionDate).append("</Data></Cell>\n");
                xml.append("   </Row>\n");
            });
            xml.append("  </Table>\n </Worksheet>\n</Workbook>");
            ctx.header("Content-Type", "application/vnd.ms-excel");
            ctx.header("Content-Disposition", "attachment; filename=\"deloitte_telemetry_report.xls\"");
            ctx.result(xml.toString());
        });

        // --- 3. JSON DATA EXPORT ---
        app.get("/api/reports/json", ctx -> {
            ctx.header("Content-Disposition", "attachment; filename=\"deloitte_dispatch_data.json\"");
            List<Incident> sorted = incidentDb.values().stream().sorted(Comparator.comparingInt(i -> i.id)).collect(Collectors.toList());
            ctx.json(new ApiResponse<>("success", "Full Database Export", sorted));
        });

        // --- CORE APIs ---
        app.get("/api/system/analytics", ctx -> {
            Map<String, Object> metrics = new HashMap<>();
            metrics.put("totalIncidents", incidentDb.size());
            metrics.put("pendingIncidents", incidentDb.values().stream().filter(i -> i.status.equals("PENDING")).count());
            metrics.put("resolvedIncidents", incidentDb.values().stream().filter(i -> i.status.equals("RESOLVED")).count());
            metrics.put("workersOnShift", workerDb.values().stream().filter(w -> w.isOnShift).count());
            ctx.json(new ApiResponse<>("success", "Metrics", metrics));
        });

        app.get("/api/incidents", ctx -> {
            for(Incident i : incidentDb.values()) {
                if(i.status.equals("PENDING")) {
                    i.matchingAgentsOnline = (int) workerDb.values().stream()
                        .filter(w -> w.city.equalsIgnoreCase(i.city) && w.isOnShift && w.isAvailable && w.skillType.equalsIgnoreCase(i.type))
                        .count();
                }
            }
            List<Incident> sorted = incidentDb.values().stream()
                .sorted(Comparator.comparingInt((Incident i) -> i.status.equals("RESOLVED") ? 0 : 1).reversed()
                .thenComparingInt(i -> i.priorityLevel).reversed()).collect(Collectors.toList());
            ctx.json(new ApiResponse<>("success", "Incidents", sorted));
        });

        app.post("/api/dispatch/assign/{id}", ctx -> {
            int incidentId = Integer.parseInt(ctx.pathParam("id"));
            Incident incident = incidentDb.get(incidentId);

            if (incident == null || !incident.status.equals("PENDING")) {
                ctx.status(HttpStatus.BAD_REQUEST).json(new ApiResponse<>("error", "Incident not found or already assigned", null)); return;
            }

            String workersParam = ctx.queryParam("workers");
            int requestedWorkers = (workersParam != null && !workersParam.isEmpty()) ? Integer.parseInt(workersParam) : incident.requiredWorkers;

            List<Worker> bestWorkers = workerDb.values().stream()
                .filter(w -> w.city.equalsIgnoreCase(incident.city) && w.isOnShift && w.isAvailable && w.skillType.equalsIgnoreCase(incident.type))
                .sorted(Comparator.comparingInt(w -> -w.skillLevel))
                .limit(requestedWorkers)
                .collect(Collectors.toList());

            if (bestWorkers.size() == requestedWorkers) {
                incident.requiredWorkers = requestedWorkers; 
                for (Worker worker : bestWorkers) {
                    worker.isAvailable = false; 
                    incident.assignedWorkerNames.add(worker.name);
                    incident.assignedWorkerIds.add(worker.id);
                }

                incident.status = "IN PROGRESS";
                incident.currentAction = "▶ " + incident.workflowSteps[0];

                Instant now = Instant.now();
                incident.startDate = TIME_FMT.format(now); 
                incident.deadlineTime = TIME_FMT.format(now.plus(6 - incident.priorityLevel, ChronoUnit.HOURS));

                ctx.json(new ApiResponse<>("success", "Dispatched " + requestedWorkers + " Agent(s)", incident));
            } else {
                ctx.status(HttpStatus.SERVICE_UNAVAILABLE).json(new ApiResponse<>("error", "Insufficient " + incident.type + " experts in " + incident.city + " right now. Requested: " + requestedWorkers + ", Available: " + bestWorkers.size(), null));
            }
        });
    }
}