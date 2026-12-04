"""Generates the Grafana dashboards in ./dashboards. Run: python3 grafana/build_dashboards.py"""
import json, os

DS = {"type": "prometheus", "uid": "prometheus"}
OUT = os.path.join(os.path.dirname(__file__), "dashboards")
APP = 'application="$application"'


class Board:
    def __init__(self):
        self.panels, self.y, self.next_id = [], 0, 1

    def _add(self, panel, w, h):
        x = sum(p["gridPos"]["w"] for p in self.panels if p["gridPos"]["y"] == self.y)
        if x + w > 24:
            self.y += max(p["gridPos"]["h"] for p in self.panels if p["gridPos"]["y"] == self.y)
            x = 0
        panel.update(id=self.next_id, datasource=DS, gridPos={"x": x, "y": self.y, "w": w, "h": h})
        self.next_id += 1
        self.panels.append(panel)

    def row(self, title):
        if self.panels:
            self.y = max(p["gridPos"]["y"] + p["gridPos"]["h"] for p in self.panels)
        self.panels.append({"type": "row", "title": title, "id": self.next_id, "collapsed": False,
                            "gridPos": {"x": 0, "y": self.y, "w": 24, "h": 1}, "panels": []})
        self.next_id += 1
        self.y += 1

    def stat(self, title, expr, unit="short", w=6, h=4, decimals=None, thresholds=None, desc=""):
        steps = thresholds or [{"color": "green", "value": None}]
        defaults = {"unit": unit, "thresholds": {"mode": "absolute", "steps": steps}}
        if decimals is not None:
            defaults["decimals"] = decimals
        self._add({"type": "stat", "title": title, "description": desc,
                   "targets": [{"refId": "A", "expr": expr, "datasource": DS}],
                   "fieldConfig": {"defaults": defaults, "overrides": []},
                   "options": {"reduceOptions": {"calcs": ["lastNotNull"], "fields": "", "values": False},
                               "colorMode": "value", "graphMode": "area", "textMode": "auto"}}, w, h)

    def ts(self, title, targets, unit="short", w=12, h=8, stack=False, desc=""):
        tg = [{"refId": chr(65 + i), "expr": e, "legendFormat": l, "datasource": DS}
              for i, (e, l) in enumerate(targets)]
        custom = {"lineWidth": 2, "fillOpacity": 15, "showPoints": "never", "spanNulls": True,
                  "stacking": {"mode": "normal" if stack else "none", "group": "A"}}
        self._add({"type": "timeseries", "title": title, "description": desc, "targets": tg,
                   "fieldConfig": {"defaults": {"unit": unit, "custom": custom}, "overrides": []},
                   "options": {"legend": {"displayMode": "list", "placement": "bottom", "showLegend": True},
                               "tooltip": {"mode": "multi", "sort": "desc"}}}, w, h)

    def save(self, uid, title, filename, variables, tags):
        dash = {"uid": uid, "title": title, "tags": tags, "timezone": "browser", "schemaVersion": 39,
                "version": 1, "editable": True, "refresh": "5s", "time": {"from": "now-15m", "to": "now"},
                "templating": {"list": variables}, "panels": self.panels,
                "links": [{"title": "Transfer Service", "type": "dashboards", "tags": ["transfer-service"],
                           "asDropdown": True, "includeVars": True, "keepTime": True}]}
        with open(os.path.join(OUT, filename), "w") as f:
            json.dump(dash, f, indent=2)
            f.write("\n")


def query_var(name, label, query, hide=0):
    return {"name": name, "label": label, "type": "query", "datasource": DS, "hide": hide,
            "query": {"query": query, "refId": "V"}, "definition": query, "refresh": 2,
            "includeAll": False, "multi": False, "sort": 1,
            "current": {}, "options": []}


APP_VAR = query_var("application", "Application", "label_values(jvm_info, application)")

# ---------------------------------------------------------------- application
b = Board()
b.row("Transfers")
b.stat("Transfers / sec", f'sum(rate(transfer_requests_total{{{APP},outcome="success"}}[1m]))',
       "reqps", decimals=2, desc="Completed transfers per second, last minute")
b.stat("Failed transfers / sec", f'sum(rate(transfer_requests_total{{{APP},outcome="failure"}}[1m])) or vector(0)',
       "reqps", decimals=2, thresholds=[{"color": "green", "value": None}, {"color": "orange", "value": 0.1},
                                         {"color": "red", "value": 1}])
b.stat("Failure ratio", f'sum(rate(transfer_requests_total{{{APP},outcome="failure"}}[5m])) '
       f'/ sum(rate(transfer_requests_total{{{APP}}}[5m]))', "percentunit", decimals=1,
       thresholds=[{"color": "green", "value": None}, {"color": "orange", "value": 0.05}, {"color": "red", "value": 0.2}],
       desc="Share of transfer attempts that failed, last 5 minutes")
b.stat("Money moved (last 1h)", f'sum(increase(transfer_amount_sum{{{APP}}}[1h]))', "none", decimals=2)
b.ts("Transfers per second by outcome",
     [(f'sum by (outcome) (rate(transfer_requests_total{{{APP}}}[1m]))', "{{outcome}}")], "reqps", stack=True)
b.ts("Failures per second by reason",
     [(f'sum by (reason) (rate(transfer_requests_total{{{APP},outcome="failure"}}[1m]))', "{{reason}}")], "reqps",
     stack=True, desc="reason = the API errorCode, e.g. INSUFFICIENT_BALANCE")
b.ts("Transfer processing time",
     [(f'histogram_quantile(0.50, sum by (le) (rate(transfer_duration_seconds_bucket{{{APP}}}[1m])))', "p50"),
      (f'histogram_quantile(0.95, sum by (le) (rate(transfer_duration_seconds_bucket{{{APP}}}[1m])))', "p95"),
      (f'histogram_quantile(0.99, sum by (le) (rate(transfer_duration_seconds_bucket{{{APP}}}[1m])))', "p99")], "s")
b.ts("Money moved per minute",
     [(f'sum(increase(transfer_amount_sum{{{APP}}}[1m]))', "amount / min")], "none")

b.row("HTTP")
b.stat("Requests / sec", f'sum(rate(http_server_requests_seconds_count{{{APP},uri!~"/actuator.*"}}[1m]))', "reqps", decimals=2)
b.stat("5xx errors / sec", f'sum(rate(http_server_requests_seconds_count{{{APP},status=~"5.."}}[1m])) or vector(0)',
       "reqps", decimals=2, thresholds=[{"color": "green", "value": None}, {"color": "red", "value": 0.01}])
b.stat("p95 latency", f'histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket'
       f'{{{APP},uri!~"/actuator.*"}}[5m])))', "s", decimals=3)
b.stat("Requests under 250 ms", f'sum(rate(http_server_requests_seconds_bucket{{{APP},uri!~"/actuator.*",le="0.25"}}[5m])) '
       f'/ sum(rate(http_server_requests_seconds_count{{{APP},uri!~"/actuator.*"}}[5m]))', "percentunit", decimals=1)
b.ts("Requests per second by endpoint",
     [(f'sum by (method, uri) (rate(http_server_requests_seconds_count{{{APP},uri!~"/actuator.*"}}[1m]))',
       "{{method}} {{uri}}")], "reqps")
b.ts("Requests per second by status",
     [(f'sum by (status) (rate(http_server_requests_seconds_count{{{APP},uri!~"/actuator.*"}}[1m]))', "{{status}}")],
     "reqps", stack=True)
b.ts("p95 latency by endpoint",
     [(f'histogram_quantile(0.95, sum by (le, method, uri) (rate(http_server_requests_seconds_bucket'
       f'{{{APP},uri!~"/actuator.*"}}[1m])))', "{{method}} {{uri}}")], "s")
b.ts("Log events per second",
     [(f'sum by (level) (rate(logback_events_total{{{APP},level=~"warn|error"}}[1m]))', "{{level}}")], "short",
     desc="WARN = rejected requests, ERROR = failures on our side")

b.row("Database connection pool (HikariCP)")
b.ts("Connections", [(f'sum(hikaricp_connections_active{{{APP}}})', "active"),
                     (f'sum(hikaricp_connections_idle{{{APP}}})', "idle"),
                     (f'sum(hikaricp_connections_pending{{{APP}}})', "waiting for a connection"),
                     (f'sum(hikaricp_connections_max{{{APP}}})', "max")], "short",
     desc="'waiting' above 0 means the pool is too small or the database is slow")
b.ts("Time to get a connection", [(f'max(hikaricp_connections_acquire_seconds_max{{{APP}}})', "max")], "s")
b.save("transfer-service-app", "Transfer Service · Application", "transfer-service-app.json", [APP_VAR],
       ["transfer-service"])

# ------------------------------------------------------------------------ JVM
b = Board()
b.row("Overview")
b.stat("Uptime", f'process_uptime_seconds{{{APP}}}', "s", decimals=0)
b.stat("Heap used", f'sum(jvm_memory_used_bytes{{{APP},area="heap"}}) / sum(jvm_memory_max_bytes{{{APP},area="heap"}})',
       "percentunit", decimals=1, thresholds=[{"color": "green", "value": None}, {"color": "orange", "value": 0.75},
                                               {"color": "red", "value": 0.9}])
b.stat("Process CPU", f'process_cpu_usage{{{APP}}}', "percentunit", decimals=1,
       thresholds=[{"color": "green", "value": None}, {"color": "orange", "value": 0.7}, {"color": "red", "value": 0.9}])
b.stat("Live threads", f'jvm_threads_live_threads{{{APP}}}', "short")

b.row("Memory")
b.ts("Heap", [(f'sum(jvm_memory_used_bytes{{{APP},area="heap"}})', "used"),
              (f'sum(jvm_memory_committed_bytes{{{APP},area="heap"}})', "committed"),
              (f'sum(jvm_memory_max_bytes{{{APP},area="heap"}})', "max")], "bytes")
b.ts("Non-heap", [(f'sum(jvm_memory_used_bytes{{{APP},area="nonheap"}})', "used"),
                  (f'sum(jvm_memory_committed_bytes{{{APP},area="nonheap"}})', "committed")], "bytes")
b.ts("Heap by memory pool", [(f'jvm_memory_used_bytes{{{APP},area="heap"}}', "{{id}}")], "bytes", stack=True)
b.ts("Allocation rate", [(f'rate(jvm_gc_memory_allocated_bytes_total{{{APP}}}[1m])', "allocated"),
                         (f'rate(jvm_gc_memory_promoted_bytes_total{{{APP}}}[1m])', "promoted to old gen")], "Bps")

b.row("Garbage collection")
b.ts("GC pauses per second", [(f'sum by (gc, cause) (rate(jvm_gc_pause_seconds_count{{{APP}}}[1m]))', "{{gc}} · {{cause}}")],
     "short")
b.ts("Time spent in GC", [(f'sum by (gc) (rate(jvm_gc_pause_seconds_sum{{{APP}}}[1m]))', "{{gc}}")], "percentunit",
     desc="Fraction of wall-clock time the JVM was paused for GC")
b.ts("Longest GC pause", [(f'max by (gc) (jvm_gc_pause_seconds_max{{{APP}}})', "{{gc}}")], "s")
b.ts("Live data after GC", [(f'jvm_gc_live_data_size_bytes{{{APP}}}', "live data"),
                            (f'jvm_gc_max_data_size_bytes{{{APP}}}', "max old gen")], "bytes")

b.row("Threads, CPU and classes")
b.ts("Threads", [(f'jvm_threads_live_threads{{{APP}}}', "live"), (f'jvm_threads_daemon_threads{{{APP}}}', "daemon"),
                 (f'jvm_threads_peak_threads{{{APP}}}', "peak")], "short")
b.ts("Thread states", [(f'jvm_threads_states_threads{{{APP}}}', "{{state}}")], "short", stack=True)
b.ts("CPU", [(f'process_cpu_usage{{{APP}}}', "this JVM"), (f'system_cpu_usage{{{APP}}}', "whole machine")],
     "percentunit")
b.ts("Tomcat request threads", [(f'tomcat_threads_busy_threads{{{APP}}}', "busy"),
                                (f'tomcat_threads_current_threads{{{APP}}}', "current"),
                                (f'tomcat_threads_config_max_threads{{{APP}}}', "max")], "short")
b.ts("Loaded classes", [(f'jvm_classes_loaded_classes{{{APP}}}', "loaded")], "short")
b.ts("Open files", [(f'process_files_open_files{{{APP}}}', "open"), (f'process_files_max_files{{{APP}}}', "max")], "short")
b.save("transfer-service-jvm", "Transfer Service · JVM", "transfer-service-jvm.json", [APP_VAR], ["transfer-service"])

# ----------------------------------------------------------------------- logs
LOKI = {"type": "loki", "uid": "loki"}
SEL = '{service=~"$service", level=~"$level"}'
FILT = ' |~ "(?i)$search" |= "$trace_id"'


def loki_ts(b, title, targets, w=12, h=8, stack=True, desc=""):
    b.ts(title, [], "short", w, h, stack, desc)
    p = b.panels[-1]
    p["datasource"] = LOKI
    p["targets"] = [{"refId": chr(65 + i), "expr": e, "legendFormat": l, "datasource": LOKI, "queryType": "range"}
                    for i, (e, l) in enumerate(targets)]


def loki_stat(b, title, expr, w=6, h=4, steps=None, desc=""):
    b.stat(title, expr, "short", w, h, 0, steps, desc)
    p = b.panels[-1]
    p["datasource"] = LOKI
    p["targets"] = [{"refId": "A", "expr": expr, "datasource": LOKI, "queryType": "instant"}]


def text_var(name, label):
    return {"name": name, "label": label, "type": "textbox", "query": "", "current": {"text": "", "value": ""},
            "hide": 0}


def custom_var(name, label, values):
    return {"name": name, "label": label, "type": "custom", "multi": True, "includeAll": True, "allValue": ".+",
            "query": ",".join(values), "current": {"text": ["All"], "value": ["$__all"]},
            "options": [{"text": v, "value": v, "selected": False} for v in values], "hide": 0}


b = Board()
b.row("Volume")
loki_stat(b, "Errors (last 15 min)", 'sum(count_over_time({service=~"$service", level="ERROR"}[15m])) or vector(0)',
          steps=[{"color": "green", "value": None}, {"color": "red", "value": 1}])
loki_stat(b, "Warnings (last 15 min)", 'sum(count_over_time({service=~"$service", level="WARN"}[15m])) or vector(0)',
          steps=[{"color": "green", "value": None}, {"color": "orange", "value": 1}])
loki_stat(b, "transfer-service lines (15 min)", 'sum(count_over_time({service="transfer-service"}[15m])) or vector(0)')
loki_stat(b, "accounts-service lines (15 min)", 'sum(count_over_time({service="accounts-service"}[15m])) or vector(0)')
loki_ts(b, "Log lines per minute by service", [(f'sum by (service) (count_over_time({SEL}{FILT} [1m]))', "{{service}}")])
loki_ts(b, "Log lines per minute by level", [(f'sum by (level) (count_over_time({SEL}{FILT} [1m]))', "{{level}}")])
b.row("Log lines (click a line to expand; a traceId opens the trace in Jaeger)")
b._add({"type": "logs", "title": "Logs: both services", "datasource": LOKI,
        "targets": [{"refId": "A", "datasource": LOKI, "queryType": "range",
                     "expr": f'{SEL}{FILT} | json | line_format "{{{{.service}}}}  {{{{.log_level}}}}  {{{{.message}}}}'
                             f'{{{{ if .error_type }}}}  [{{{{.error_type}}}}: {{{{.error_message}}}}]{{{{ end }}}}"'}],
        "options": {"showTime": True, "showLabels": False, "wrapLogMessage": True, "sortOrder": "Descending",
                    "enableLogDetails": True, "dedupStrategy": "none", "prettifyLogMessage": False}}, 24, 16)
b.save("transfer-service-logs", "Transfer Service · Logs", "transfer-service-logs.json",
       [custom_var("service", "Service", ["transfer-service", "accounts-service"]),
        custom_var("level", "Level", ["ERROR", "WARN", "INFO", "DEBUG"]),
        text_var("search", "Search text"), text_var("trace_id", "Trace id")],
       ["transfer-service"])

print("written:", sorted(os.listdir(OUT)))
