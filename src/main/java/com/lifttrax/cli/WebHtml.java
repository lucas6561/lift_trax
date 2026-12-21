package com.lifttrax.cli;

/** Shared HTML helpers for the lightweight embedded web UI. */
final class WebHtml {
  private static final String PAGE_TEMPLATE =
      """
            <!DOCTYPE html>
            <html lang='en' data-theme='dark'>
            <head>
              <meta charset='utf-8'/>
              <meta name='viewport' content='width=device-width, initial-scale=1'/>
              <meta name='theme-color' content='#0f766e'/>
              <title>%s</title>
              <link rel='manifest' href='/manifest.webmanifest'/>
              <link rel='icon' href='/pwa-icon.svg' type='image/svg+xml'/>
              <link rel='stylesheet' href='https://cdn.jsdelivr.net/npm/@picocss/pico@2/css/pico.min.css'/>
              <style>
            %s
              </style>
            </head>
            <body>
            <main class='container'>
            %s
            </main>
            %s
            </body>
            </html>
            """;

  private static final String BASE_STYLES =
      """
                :root {
                  --pico-font-family: Inter, -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
                  --pico-font-size: 84%;
                  --pico-line-height: 1.25;
                  --pico-form-element-spacing-vertical: 0.28rem;
                  --pico-form-element-spacing-horizontal: 0.45rem;
                  --pico-spacing: 0.65rem;
                }
                body {
                  background: radial-gradient(circle at top, #0b1736, #0a1022 45%, #070d1a);
                  min-height: 100vh;
                }
                main.container {
                  max-width: 1280px;
                  padding-top: 0.35rem;
                  padding-bottom: 0.7rem;
                }
                h1, h2, h3 {
                  margin-top: 0.2rem;
                  margin-bottom: 0.45rem;
                  line-height: 1.15;
                }
                h2 { font-size: 1.35rem; }
                p, li { margin-bottom: 0.3rem; }
                label { margin-bottom: 0.2rem; }
                input, select, textarea, button { margin-bottom: 0.3rem; }
                .skip-link { position: fixed; z-index: 100; top: 0.4rem; left: 0.4rem; transform: translateY(-180%); padding: 0.55rem 0.7rem; border-radius: 0.4rem; background: #f8fafc; color: #0f172a; font-weight: 700; }
                .skip-link:focus { transform: translateY(0); }
                .app-shell { min-height: calc(100vh - 1rem); }
                .app-header { position: sticky; top: 0; z-index: 20; display: flex; justify-content: space-between; align-items: center; gap: 0.75rem; min-height: 3.7rem; padding: 0.45rem 0.65rem; border: 1px solid rgba(148, 163, 184, 0.3); border-radius: 0.75rem; background: rgba(7, 13, 26, 0.96); box-shadow: 0 0.4rem 1.2rem rgba(0, 0, 0, 0.16); }
                .app-brand { display: inline-flex; align-items: center; gap: 0.55rem; color: #f8fafc; font-size: 1.05rem; font-weight: 800; text-decoration: none; }
                .app-brand-mark { display: inline-grid; place-items: center; width: 2rem; height: 2rem; border-radius: 0.55rem; background: linear-gradient(135deg, #14b8a6, #0f766e); color: #ecfeff; font-size: 0.75rem; letter-spacing: 0.03em; }
                .app-frame { display: grid; grid-template-columns: 11.5rem minmax(0, 1fr); gap: 0.8rem; align-items: start; padding-top: 0.8rem; }
                .app-sidebar { position: sticky; top: 4.6rem; }
                .primary-navigation ul,
                .mobile-primary-navigation ul { list-style: none; padding: 0; margin: 0; }
                .primary-navigation ul { display: grid; gap: 0.28rem; }
                .primary-navigation a { display: flex; align-items: center; gap: 0.55rem; min-height: 2.7rem; padding: 0.48rem 0.65rem; border: 1px solid transparent; border-radius: 0.55rem; color: #cbd5e1; text-decoration: none; font-weight: 650; }
                .primary-navigation a:hover { border-color: rgba(45, 212, 191, 0.45); background: rgba(15, 118, 110, 0.12); }
                .primary-navigation a.is-current { border-color: rgba(45, 212, 191, 0.62); border-left: 4px solid #2dd4bf; background: rgba(15, 118, 110, 0.24); color: #f0fdfa; }
                .nav-icon { display: inline-grid; place-items: center; width: 1.3rem; height: 1.3rem; color: #5eead4; font-size: 0.85rem; }
                .app-content { min-width: 0; border: 1px solid rgba(148, 163, 184, 0.27); border-radius: 0.75rem; padding: 0.75rem; background: rgba(12, 22, 41, 0.82); backdrop-filter: blur(4px); }
                .app-content:focus { outline: none; }
                .breadcrumbs { margin-bottom: 0.55rem; }
                .breadcrumbs ol { display: flex; flex-wrap: wrap; gap: 0.28rem; list-style: none; padding: 0; margin: 0; color: var(--pico-muted-color); font-size: 0.78rem; }
                .breadcrumbs li:not(:last-child)::after { content: '/'; margin-left: 0.28rem; color: #64748b; }
                .breadcrumbs a { color: #99f6e4; }
                .page-heading { display: flex; justify-content: space-between; align-items: end; gap: 0.8rem; flex-wrap: wrap; padding-bottom: 0.55rem; margin-bottom: 0.65rem; border-bottom: 1px solid rgba(148, 163, 184, 0.25); }
                .page-heading h1 { margin-bottom: 0.12rem; }
                .page-heading p { margin-bottom: 0; }
                .secondary-navigation { margin-bottom: 0.65rem; }
                .secondary-navigation ul { display: flex; flex-wrap: wrap; gap: 0.35rem; list-style: none; padding: 0; margin: 0; }
                .secondary-navigation a { display: inline-flex; align-items: center; min-height: 2.15rem; padding: 0.3rem 0.58rem; border: 1px solid var(--pico-muted-border-color); border-radius: 999px; color: #cbd5e1; text-decoration: none; font-size: 0.8rem; }
                .secondary-navigation a[aria-current='page'] { border-color: var(--pico-primary-border); background: var(--pico-primary); color: var(--pico-primary-inverse); }
                .task-callout { display: flex; justify-content: space-between; align-items: center; gap: 0.7rem; padding: 0.6rem; margin-bottom: 0.65rem; border: 1px solid rgba(56, 189, 248, 0.42); border-left: 4px solid #38bdf8; border-radius: 0.55rem; background: rgba(8, 47, 73, 0.2); }
                .task-callout h2,
                .task-callout p { margin-bottom: 0.15rem; }
                .page-actions { margin: 0.5rem 0; }
                .mobile-primary-navigation { display: none; }
                .app-profile-slot { margin-left: auto; }
                .auth-bar { display: flex; justify-content: flex-end; align-items: center; gap: 0.45rem; margin: 0; }
                .auth-bar form { margin: 0; }
                .tabs { display: flex; gap: 0.35rem; margin-bottom: 0.55rem; flex-wrap: wrap; }
                .tab { border: 1px solid var(--pico-muted-border-color); background: var(--pico-card-sectioning-background-color); color: var(--pico-color); padding: 0.24rem 0.52rem; border-radius: 999px; font-size: 0.8rem; }
                .tab.is-active { border-color: var(--pico-primary-border); color: var(--pico-primary-inverse); background: var(--pico-primary); }
                .tab-panel { display: none; border: 1px solid var(--pico-muted-border-color); border-radius: 0.7rem; padding: 0.62rem; background: rgba(12, 22, 41, 0.82); backdrop-filter: blur(4px); }
                .tab-panel.is-active { display: block; }
                .daily-dashboard { display: flex; flex-direction: column; gap: 0.65rem; }
                .dashboard-hero { display: flex; justify-content: space-between; align-items: center; gap: 0.75rem; border: 1px solid rgba(34, 197, 94, 0.48); border-left: 4px solid #22c55e; border-radius: 0.6rem; padding: 0.7rem; background: linear-gradient(90deg, rgba(20, 83, 45, 0.34), rgba(30, 41, 59, 0.42)); }
                .dashboard-hero h2 { margin-bottom: 0.18rem; }
                .dashboard-date { color: #facc15; font-weight: 700; margin-bottom: 0.12rem; }
                .dashboard-primary-action { min-width: 6rem; text-align: center; }
                .dashboard-section { border: 1px solid var(--pico-muted-border-color); border-radius: 0.55rem; padding: 0.55rem; background: rgba(7, 13, 26, 0.54); }
                .dashboard-section h3 { margin-bottom: 0.42rem; }
                .dashboard-work-list,
                .dashboard-history-list { display: grid; gap: 0.45rem; list-style: none; padding: 0; margin: 0; }
                .dashboard-work-item,
                .dashboard-history-item { display: grid; grid-template-columns: minmax(170px, 1fr) auto auto; gap: 0.55rem; align-items: center; border: 1px solid rgba(148, 163, 184, 0.34); border-radius: 0.5rem; padding: 0.5rem; background: rgba(15, 23, 42, 0.72); }
                .dashboard-work-item p,
                .dashboard-history-item p { margin-bottom: 0; }
                .dashboard-pill { border: 1px solid rgba(250, 204, 21, 0.48); border-radius: 999px; padding: 0.14rem 0.45rem; color: #fde68a; font-size: 0.78rem; white-space: nowrap; }
                .dashboard-empty { border-style: dashed; border-color: rgba(250, 204, 21, 0.5); }
                .tab-filter-bar { display: flex; flex-wrap: wrap; gap: 0.45rem; margin-bottom: 0.55rem; align-items: flex-start; }
                .tab-filter-bar label { display: flex; align-items: center; gap: 0.4rem; }
                .js-filter-muscle { min-width: 7rem; }
                .js-clear-filters { align-self: center; flex: 0 0 auto; white-space: nowrap; }
                .query-form { display: flex; gap: 0.42rem; align-items: center; flex-wrap: wrap; margin-bottom: 0.45rem; }
                .query-form label { display: flex; align-items: center; gap: 0.4rem; }
                .compact-actions button,
                .compact-btn {
                  width: auto;
                  flex: 0 0 auto;
                  padding: 0.2rem 0.5rem;
                  font-size: 0.8rem;
                  line-height: 1.1;
                  margin-bottom: 0;
                }
                .danger { color: #fca5a5; border-color: rgba(248, 113, 113, 0.55); }
                .query-output { border: 1px solid var(--pico-muted-border-color); border-radius: 0.45rem; padding: 0.55rem; white-space: pre-wrap; }
                .add-execution-form { display: flex; flex-direction: column; gap: 0.48rem; max-width: 900px; border: 1px solid var(--pico-muted-border-color); border-radius: 0.65rem; padding: 0.58rem; }
                .add-execution-form fieldset { border: 1px solid var(--pico-muted-border-color); border-radius: 0.55rem; padding: 0.4rem; margin-bottom: 0.2rem; }
                .quick-log-presets { display: flex; flex-wrap: wrap; gap: 0.35rem; align-items: center; padding: 0.4rem; border: 1px solid rgba(56, 189, 248, 0.45); border-radius: 0.55rem; background: rgba(14, 116, 144, 0.12); }
                .quick-log-label { margin-right: 0.1rem; font-weight: 700; color: #bae6fd; }
                .set-entry-mode { border-color: rgba(34, 197, 94, 0.42); background: rgba(20, 83, 45, 0.14); }
                .set-entry-mode-choice { margin-bottom: 0.4rem; }
                .individual-sets-details { border: 1px dashed var(--pico-muted-border-color); border-radius: 0.45rem; padding: 0.35rem 0.45rem; }
                .individual-sets-details > summary { cursor: pointer; color: var(--pico-primary); }
                .individual-sets-details[open] > summary { margin-bottom: 0.42rem; }
                .segmented { display: flex; flex-wrap: wrap; gap: 0.4rem; }
                .stacked-row { display: flex; flex-wrap: wrap; gap: 0.45rem; align-items: center; }
                .js-session-load-last { min-height: 44px; padding: 0.5rem 0.75rem; font-size: 0.9rem; }
                .add-actions { display: flex; justify-content: flex-end; margin-bottom: 0.35rem; }
                .new-lift-details { width: min(820px, 100%); }
                .new-lift-details > summary { cursor: pointer; color: var(--pico-primary); margin-bottom: 0.5rem; }
                .new-lift-form { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.45rem; padding: 0.5rem; border: 1px solid var(--pico-muted-border-color); border-radius: 0.7rem; }
                .execution-lift-group { margin-bottom: 0.3rem; border: 1px solid var(--pico-muted-border-color); border-radius: 0.5rem; padding: 0.14rem 0.4rem; }
                .execution-lift-toggle { cursor: pointer; display: block; width: 100%; padding: 0.22rem 0.16rem; user-select: none; }
                .execution-lift-toggle::-webkit-details-marker { margin-right: 0.35rem; }
                .execution-list { list-style: none; padding-left: 0; margin-left: 0; }
                .execution-item { min-width: 0; border-bottom: 1px solid rgba(148, 163, 184, 0.18); padding: 0.18rem 0; }
                .execution-row-actions { display: flex; gap: 0.35rem; align-items: center; flex: 0 0 auto; }
                .execution-row-actions .compact-btn { min-inline-size: 4.4rem; min-height: 2rem; }
                .execution-row-actions .danger { margin-left: 0.35rem; }
                .js-exec-view,
                .execution-edit-form,
                .js-edit-sets,
                .js-set-row { min-width: 0; }
                .execution-text { min-width: 0; overflow-wrap: anywhere; }
                .lift-trends { border: 1px solid var(--pico-muted-border-color); border-radius: 0.5rem; padding: 0.58rem; margin: 0.55rem 0; background: rgba(7, 13, 26, 0.54); }
                .lift-trends-header { display: flex; justify-content: space-between; gap: 0.55rem; align-items: baseline; flex-wrap: wrap; }
                .lift-trends-header h2,
                .lift-trends-header p { margin-bottom: 0.32rem; }
                .lift-trend-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(170px, 1fr)); gap: 0.5rem; }
                .lift-trend-card { min-width: 0; border: 1px solid rgba(148, 163, 184, 0.34); border-radius: 0.5rem; padding: 0.48rem; background: rgba(15, 23, 42, 0.72); }
                .lift-trend-label { margin-bottom: 0.16rem; color: #fde68a; font-size: 0.78rem; font-weight: 700; }
                .lift-trend-value { margin-bottom: 0.12rem; font-weight: 700; overflow-wrap: anywhere; }
                .lift-trend-detail { margin-bottom: 0; overflow-wrap: anywhere; }
                .status { border-radius: 0.4rem; padding: 0.35rem 0.5rem; font-weight: 600; margin-bottom: 0.4rem; }
                .status.success { border: 1px solid #15803d; color: #86efac; background: #052e16; }
                .status.error { border: 1px solid #b91c1c; color: #fca5a5; background: #450a0a; }
                .muted { color: var(--pico-muted-color); }
                .planned-import-form { max-width: 760px; margin: 0.25rem 0 0.55rem; }
                .planned-import-layout { display: grid; grid-template-columns: minmax(260px, 1fr) minmax(220px, 0.85fr); gap: 0.75rem; align-items: stretch; }
                .planned-file-zone { display: grid; grid-template-columns: auto 1fr; gap: 0.6rem; align-items: center; border: 1px dashed #38bdf8; border-radius: 0.65rem; padding: 0.75rem; background: rgba(14, 116, 144, 0.12); }
                .planned-file-input { position: absolute; inline-size: 1px; block-size: 1px; width: 1px !important; height: 1px !important; padding: 0; margin: -1px; overflow: hidden; clip: rect(0 0 0 0); opacity: 0; pointer-events: none; }
                .planned-file-picker { display: inline-flex; align-items: center; justify-content: center; min-height: 2.1rem; padding: 0.28rem 0.68rem; border-radius: 0.45rem; border: 1px solid #22c55e; color: #dcfce7; background: rgba(21, 128, 61, 0.32); cursor: pointer; margin: 0; white-space: nowrap; }
                .planned-file-picker:hover { border-color: #86efac; background: rgba(22, 163, 74, 0.42); }
                .planned-file-meta { min-width: 0; display: flex; flex-direction: column; gap: 0.12rem; }
                .planned-file-meta strong { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
                .planned-import-actions { display: flex; flex-direction: column; justify-content: center; gap: 0.45rem; border-left: 1px solid var(--pico-muted-border-color); padding-left: 0.75rem; }
                .planned-import-actions .status,
                .planned-import-actions p { margin-bottom: 0; }
                .planned-import-actions .success { color: #86efac; }
                .planned-import-actions .error { color: #fca5a5; }
                .planned-output-form { margin: 0.45rem 0 0.65rem; }
                .planned-output-buttons { align-items: stretch; }
                .saved-workout { max-width: 760px; }
                .saved-workout h3 { overflow-wrap: anywhere; }
                .saved-workout details { margin-top: 0.6rem; }
                .saved-workout summary { min-height: 44px; padding-top: 0.5rem; }
                .planned-output-buttons .compact-btn,
                .planned-file-picker { min-height: 48px; padding: 0.6rem 0.75rem; }
                .planned-workalong-form { max-width: 620px; display: flex; flex-direction: column; gap: 0.55rem; }
                .planned-workalong-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0.55rem; }
                .planned-week { margin-top: 0.75rem; }
                .preview-week-navigation { display: block; margin: 0.75rem 0; padding: 0.55rem; border: 1px solid var(--pico-muted-border-color); border-radius: 0.5rem; background: #0f172a; }
                .preview-week-navigation.is-enhanced { position: sticky; top: calc(var(--preview-header-height, 4rem) + 0.35rem); z-index: 10; }
                .preview-week-controls:not([hidden]) { display: grid; grid-template-columns: auto minmax(7rem, 1fr) auto; gap: 0.4rem; align-items: end; }
                .preview-week-controls label, .preview-week-controls select, .preview-week-controls button { margin-bottom: 0; }
                .preview-week-controls button, .preview-week-controls select { min-height: 44px; padding: 0.45rem; font-size: 0.85rem; }
                .preview-week-current { grid-column: 1 / -1; color: #5eead4; font-size: 0.85rem; }
                .preview-week-links a { display: inline-block; min-height: 44px; padding: 0.35rem; }
                .preview-week-heading { scroll-margin-top: calc(var(--preview-header-height, 4rem) + var(--preview-navigation-height, 0px) + 1rem); }
                .preview-week-heading[aria-current='location'] { color: #5eead4; }
                .preview-week-heading:focus-visible { outline: 2px solid #5eead4; outline-offset: 0.2rem; }
                .planned-day { border-top: 1px solid var(--pico-muted-border-color); padding-top: 0.5rem; margin-top: 0.55rem; }
                .planned-block { border: 1px solid var(--pico-muted-border-color); border-radius: 0.5rem; padding: 0.5rem; margin-bottom: 0.5rem; background: rgba(9, 16, 30, 0.7); }
                .planned-block header h4 { margin-bottom: 0.15rem; }
                .planned-exercise-list { margin-bottom: 0; }
                .planned-exercise-list li { margin-bottom: 0.5rem; }
                .planned-history { display: flex; flex-wrap: wrap; gap: 0.35rem 0.8rem; margin-top: 0.18rem; color: var(--pico-muted-color); }
                .planned-notes { margin-bottom: 0.45rem; }
                .planned-day .compact-actions { margin-top: 0.4rem; }
                .planned-session-resume { border: 1px solid rgba(250, 204, 21, 0.58); border-left: 4px solid #facc15; border-radius: 0.6rem; padding: 0.7rem; margin-bottom: 0.8rem; background: rgba(66, 54, 12, 0.28); }
                .planned-session-resume h2 { margin-bottom: 0.3rem; }
                .planned-session-resume-list { display: grid; gap: 0.5rem; list-style: none; margin: 0; padding: 0; }
                .planned-session-resume-item { display: grid; grid-template-columns: minmax(180px, 1fr) auto auto; gap: 0.5rem; align-items: center; }
                .planned-session-resume-item p { margin: 0; }
                .planned-session-form { display: flex; flex-direction: column; gap: 0.65rem; }
                .session-device-status { margin-bottom: 0.25rem; }
                .session-date { max-width: 15rem; }
                .freestyle-workout .session-exercise > header { display: flex; flex-direction: row; align-items: end; }
                .freestyle-workout .session-exercise > header label { flex: 1; min-width: 0; margin: 0; }
                .freestyle-workout .session-exercise > header :is(button, select) { margin-bottom: 0; min-height: 44px; }
                .freestyle-workout :is(.js-warmup-calculate, .js-add-exercise, .js-session-next-block),
                .page-heading a[href='/freestyle-workout'] { min-height: 44px; padding: 0.6rem 0.9rem; font-size: 0.95rem; }
                .page-heading a[href='/freestyle-workout'] { display: inline-flex; justify-content: center; align-items: center; }
                .freestyle-workout .js-add-exercise { margin: 0.65rem 0 0; }
                .freestyle-workout .session-block { min-width: 0; }
                .session-block-nav { display: grid; grid-template-columns: minmax(150px, 1fr) minmax(130px, 1fr) auto auto; gap: 0.55rem; align-items: center; border: 1px solid rgba(34, 197, 94, 0.58); border-radius: 0.6rem; padding: 0.48rem; background: rgba(7, 13, 26, 0.96); }
                .session-block-summary { display: flex; flex-direction: column; gap: 0.08rem; min-width: 0; }
                .session-block-summary span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
                .session-block-nav progress { margin: 0; }
                .session-block-peek-openers { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0.35rem; }
                .session-block-peek-openers button { min-height: 2.35rem; margin: 0; white-space: nowrap; }
                .session-block-nav .js-session-skip-block { min-height: 2.35rem; margin: 0; white-space: nowrap; }
                .session-block-nav .js-session-block-save-status { grid-column: 1 / -1; }
                .session-block-actions { display: flex; justify-content: flex-end; gap: 0.35rem; margin-top: 0.15rem; }
                .session-block-actions button { min-height: 2.35rem; margin: 0; white-space: nowrap; }
                .session-block-peek { width: min(46rem, calc(100% - 2rem)); max-height: 88vh; padding: 0; border: 1px solid rgba(34, 197, 94, 0.72); border-radius: 0.7rem; background: #09101e; color: var(--pico-color); }
                .session-block-peek::backdrop { background: rgba(2, 6, 23, 0.78); backdrop-filter: blur(2px); }
                .session-block-peek > article { max-height: 88vh; margin: 0; padding: 0.8rem; overflow-y: auto; background: #09101e; }
                .session-block-peek-header { position: sticky; top: -0.8rem; z-index: 2; display: flex; justify-content: space-between; align-items: start; gap: 0.75rem; padding: 0.8rem 0 0.55rem; background: #09101e; border-bottom: 1px solid rgba(148, 163, 184, 0.34); }
                .session-block-peek-header h2 { margin-bottom: 0; }
                .session-block-peek-header button { flex: 0 0 auto; margin: 0; }
                .session-block-peek-explanation { margin: 0.65rem 0; }
                .session-block-peek-preview > p:first-child { margin-bottom: 0.45rem; }
                .session-block-peek-exercise { border: 1px solid rgba(148, 163, 184, 0.34); border-radius: 0.5rem; padding: 0.6rem; margin-top: 0.55rem; background: rgba(15, 23, 42, 0.72); }
                .session-block-peek-exercise h3 { margin-bottom: 0.35rem; }
                .session-block-peek-actions { position: sticky; bottom: -0.8rem; z-index: 2; display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 0.4rem; padding: 0.6rem 0 0.8rem; margin-top: 0.75rem; background: #09101e; border-top: 1px solid rgba(148, 163, 184, 0.34); }
                .session-block-peek-actions button { margin: 0; }
                .medley, .medley-editor { min-width: 0; overflow-wrap: anywhere; }
                .medley .round-action { width: 100%; min-height: 3.6rem; font-weight: 700; font-size: 1.25rem; margin: .45rem 0; }
                .medley .clock { font-size: clamp(2.4rem, 11vw, 4.6rem); line-height: 1.2; text-align: center; font-variant-numeric: tabular-nums; color: #5eead4; }
                .medley .clock.over { color: #ffb86b; }
                .medley .recovery { font-variant-numeric: tabular-nums; color: #5eead4; font-weight: 650; }
                .medley ol { padding-left: 1.45rem; }
                .medley li { padding-bottom: .35rem; }
                .medley li span { display: block; }
                .medley-fields { display: grid; grid-template-columns: repeat(auto-fit,minmax(min(100%, 9rem),1fr)); gap: .5rem; }
                .medley-fields label, .medley-fields input, .medley-fields select, .medley-editor select { min-width: 0; width: 100%; margin: 0; }
                .medley details, .medley-editor article { padding: .6rem; border: 1px solid var(--pico-muted-border-color); border-radius: .6rem; margin: .5rem 0; }
                .medley button.secondary, .medley-editor button.secondary { min-height: 2.75rem; font-size: .95rem; margin: .2rem .35rem .2rem 0; }
                .session-block { border: 1px solid var(--pico-muted-border-color); border-radius: 0.6rem; padding: 0.58rem; background: rgba(9, 16, 30, 0.7); }
                .session-block.is-current { border-color: rgba(34, 197, 94, 0.58); }
                .session-block-label { display: inline-block; margin-bottom: 0.22rem; color: #86efac; font-size: 0.76rem; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; }
                .session-exercise { border: 1px solid rgba(148, 163, 184, 0.34); border-radius: 0.5rem; padding: 0.5rem; margin-top: 0.5rem; background: rgba(15, 23, 42, 0.72); }
                .session-exercise.is-swapped { border-color: rgba(56, 189, 248, 0.72); }
                .session-exercise > header { display: flex; justify-content: space-between; align-items: end; gap: 0.5rem; }
                .session-exercise > header h3 { margin-bottom: 0.42rem; }
                .session-swap-controls { margin: 0.15rem 0 0.45rem; }
                .session-swap-controls button { margin-bottom: 0; }
                .session-swap-panel { border-left: 2px solid #38bdf8; margin-top: 0.4rem; padding: 0.25rem 0 0.1rem 0.55rem; }
                .session-swap-panel label,
                .session-swap-panel p { margin-bottom: 0.28rem; }
                .session-lift-note { border-left: 3px solid #22c55e; padding: 0.32rem 0.5rem; margin: 0.35rem 0 0.45rem; background: rgba(20, 83, 45, 0.18); color: #dcfce7; overflow-wrap: anywhere; }
                .session-history { display: flex; flex-wrap: wrap; gap: 0.32rem 0.75rem; border: 1px solid rgba(250, 204, 21, 0.36); border-radius: 0.45rem; padding: 0.36rem 0.46rem; margin: 0.35rem 0 0.45rem; background: rgba(113, 63, 18, 0.18); color: #fde68a; }
                .session-history span { overflow-wrap: anywhere; }
                .session-guidance { border: 1px solid rgba(148, 163, 184, 0.34); border-radius: 0.45rem; margin: 0.35rem 0; padding: 0 0.5rem; }
                .session-guidance > summary { min-height: 44px; display: list-item; align-content: center; margin: 0; padding: 0.55rem 0; font-weight: 600; cursor: pointer; }
                .session-guidance > summary:focus-visible { outline: 2px solid #38bdf8; outline-offset: 2px; }
                .session-guidance[open] { padding-bottom: 0.45rem; }
                .session-guidance > ol { margin-bottom: 0; }
                .session-warmup select { min-height: 44px; width: 100%; }
                .session-plates { overflow-wrap: anywhere; }
                .session-plates select { min-height: 44px; width: 100%; }
                .session-plates p:last-child { margin-bottom: 0; }
                .session-plates-sr { position: absolute; width: 1px; height: 1px; padding: 0; margin: -1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }
                .session-plates-visual { border: 1px solid #347b80; border-radius: 0.5rem; padding: 0.7rem 0.55rem; background: #0a2029; margin: 0.5rem 0; }
                .session-plates-heading { color: #a7f3d0; font-size: 1.15rem; font-weight: 800; margin-bottom: 0.2rem; }
                .session-plates-instruction { color: #cbd5e1; margin-bottom: 0.4rem; }
                .session-plates-load-status { font-weight: 600; margin-bottom: 0.6rem; }
                .session-plate-stack { position: relative; display: flex; align-items: center; gap: 3px; min-height: 164px; padding-right: 14px; isolation: isolate; }
                .session-plate-stack::before { content: ''; position: absolute; height: 16px; left: 0; right: 0; top: calc(50% - 8px); background: linear-gradient(#dce5ef, #718096 50%, #cbd5e1); border-radius: 3px; z-index: -1; }
                .session-plate-bar { font-size: 0.65rem; font-weight: 800; color: #071826; width: 27px; flex: 0 0 27px; text-align: center; }
                .session-plate-shoulder { width: 7px; flex: 0 0 7px; height: 52px; border-radius: 2px; background: linear-gradient(90deg, #64748b, #e2e8f0, #64748b); margin-right: 3px; }
                .session-plate-disc { position: relative; display: flex; flex-direction: column; align-items: center; justify-content: center; flex: 0 1 40px; min-width: 23px; height: var(--plate-height); border: 2px solid #94a3b8; border-radius: 7px; background: linear-gradient(90deg, #243447, #3c5169 45%, #1c2d3f); box-shadow: 2px 2px 0 #020617; color: #fff; }
                .session-plate-disc strong { font-size: 0.95rem; color: #fff; line-height: 1.2; }
                .session-plate-unit { font-size: 0.65rem; line-height: 1.2; }
                .session-plate-count { position: absolute; bottom: -23px; font-size: 0.75rem; font-weight: 700; color: #a7f3d0; max-width: 100%; overflow-wrap: anywhere; }
                .session-plates-recipe { font-size: 1rem; font-weight: 700; color: #f8fafc; margin: 0.35rem 0 0.2rem; }
                .session-plates-direction { color: #94a3b8; font-size: 0.8rem; margin-bottom: 0.65rem; }
                .session-plates-verification { border-top: 1px solid #347b80; padding-top: 0.55rem; color: #cbd5e1; font-size: 0.85rem; }
                .session-plates-assumptions { font-size: 0.8rem; }
                .session-warmup { border: 1px solid rgba(56, 189, 248, 0.48); border-left: 4px solid #38bdf8; border-radius: 0.5rem; padding: 0.48rem 0.55rem; margin: 0.4rem 0 0.5rem; background: rgba(8, 47, 73, 0.28); }
                .session-warmup h4 { margin-bottom: 0.22rem; }
                .session-warmup p { margin-bottom: 0.3rem; }
                .session-warmup ol { margin-bottom: 0.35rem; }
                .session-warmup-weight { color: #bae6fd; white-space: nowrap; }
                .session-warmup-backoff { border-top: 1px solid rgba(56, 189, 248, 0.3); padding-top: 0.35rem; }
                .session-warmup-caution { color: #fde68a; font-weight: 600; }
                .session-exercise.is-skipped,
                .session-set.is-skipped { opacity: 0.62; }
                .session-set { border: 1px dashed var(--pico-muted-border-color); border-radius: 0.45rem; padding: 0.4rem; margin: 0.4rem 0; }
                .session-set p { margin-bottom: 0.28rem; }
                .session-set-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(115px, 1fr)); gap: 0.35rem; }
                .session-set-grid label { min-width: 0; }
                .session-set-grid input,
                .session-set-grid select { width: 100%; }
                .session-entry-primary { display: grid; grid-template-columns: minmax(180px, 1.4fr) repeat(3, minmax(86px, 0.7fr)); gap: 0.4rem; align-items: end; border: 1px solid rgba(34, 197, 94, 0.42); border-radius: 0.55rem; padding: 0.48rem; background: rgba(20, 83, 45, 0.14); }
                .session-entry-primary label { min-width: 0; margin: 0; }
                .session-entry-primary input,
                .session-entry-primary select { min-width: 0; width: 100%; margin-bottom: 0; }
                .session-entry-weight-control { display: grid; grid-template-columns: minmax(0, 1fr) 4.25rem; gap: 0.3rem; }
                .session-entry-more { border: 1px solid var(--pico-muted-border-color); border-radius: 0.5rem; padding: 0 0.45rem; }
                .session-entry-more > summary { display: flex; align-items: center; min-height: 2.65rem; color: var(--pico-primary); cursor: pointer; font-weight: 700; }
                .session-entry-options { display: grid; gap: 0.45rem; padding-bottom: 0.45rem; }
                .session-entry-options fieldset { min-width: 0; margin: 0; }
                .session-entry-meta { align-items: center; }
                .missed-target-option { display: flex; align-items: center; gap: 0.5rem; min-height: 2.75rem; margin-bottom: 0; cursor: pointer; }
                .missed-target-option input[type='checkbox'] { flex: 0 0 auto; width: 1.25rem; height: 1.25rem; min-height: 0; margin: 0; }
                .missed-target-help { display: block; margin: 0 0 0.45rem; color: var(--pico-muted-color); }
                .save-execution-btn,
                .save-workout-session-btn { min-height: 2.75rem; }
                .save-workout-session-btn { position: sticky; bottom: 0.35rem; margin-bottom: 0; box-shadow: 0 0 0 2px rgba(7, 13, 26, 0.82); }
                @media (max-width: 720px) {
                  html { scroll-padding-bottom: calc(3.5rem + env(safe-area-inset-bottom)); }
                  main.container { padding-left: 0.35rem; padding-right: 0.35rem; }
                  .app-shell { min-height: auto; }
                  .app-header { min-height: 3.35rem; padding: 0.38rem 0.48rem; }
                  .app-brand-mark { width: 1.8rem; height: 1.8rem; }
                  .auth-bar { gap: 0.3rem; }
                  .auth-bar a { max-width: 9.5rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
                  .auth-bar .compact-btn { padding: 0.24rem 0.42rem; }
                  .app-frame { display: block; padding-top: 0.45rem; }
                  .app-sidebar { display: none; }
                  .app-content { border-radius: 0.62rem; padding: 0.55rem 0.45rem; }
                  .breadcrumbs { margin-bottom: 0.42rem; }
                  .mobile-primary-navigation { display: block; position: static; margin-top: 0.45rem; padding: 0.32rem; border: 1px solid rgba(148, 163, 184, 0.42); border-radius: 0.8rem; background: rgba(7, 13, 26, 0.98); }
                  .mobile-primary-navigation ul { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 0.12rem; }
                  .mobile-primary-navigation a { display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 0.08rem; min-height: 3.4rem; padding: 0.22rem 0.08rem; border-radius: 0.55rem; color: #94a3b8; text-decoration: none; font-size: 0.67rem; line-height: 1; }
                  .mobile-primary-navigation a.is-current { background: rgba(15, 118, 110, 0.34); color: #f0fdfa; }
                  .mobile-primary-navigation .nav-icon { height: 1.15rem; }
                  .page-heading { align-items: stretch; }
                  .page-heading .compact-actions { width: 100%; }
                  .page-heading .compact-actions > * { flex: 1 1 auto; text-align: center; }
                  .task-callout { align-items: stretch; flex-direction: column; }
                  .task-callout .compact-btn { width: 100%; text-align: center; }
                  .dashboard-hero { align-items: stretch; flex-direction: column; }
                  .dashboard-work-item,
                  .dashboard-history-item { grid-template-columns: 1fr; align-items: start; }
                  .dashboard-primary-action,
                  .dashboard-work-item .compact-btn,
                  .dashboard-history-item .compact-btn { width: 100%; }
                  .planned-import-layout { grid-template-columns: 1fr; }
                  .planned-import-actions { border-left: 0; border-top: 1px solid var(--pico-muted-border-color); padding-left: 0; padding-top: 0.65rem; }
                  .planned-workalong-grid { grid-template-columns: 1fr; }
                  .preview-week-controls:not([hidden]) { grid-template-columns: repeat(2, minmax(0, 1fr)); }
                  .preview-week-controls label { grid-column: 1 / -1; grid-row: 1; }
                  .tabs { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); }
                  .tab { min-width: 0; width: 100%; }
                  .tab-panel { padding: 0.45rem; }
                  .tab-filter-bar { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); align-items: end; }
                  .tab-filter-bar label { min-width: 0; flex-direction: column; align-items: stretch; gap: 0.2rem; }
                  .tab-filter-bar label:first-child { grid-column: 1 / -1; }
                  .tab-filter-bar input,
                  .tab-filter-bar select { min-width: 0; width: 100%; }
                  .js-clear-filters { align-self: end; width: 100%; }
                  .add-execution-form { min-width: 0; border: 0; padding: 0; }
                  .add-execution-form fieldset { min-width: 0; }
                  .add-execution-form .stacked-row { align-items: stretch; }
                  .add-execution-form .stacked-row > label { flex: 1 1 8rem; min-width: 0; }
                  .add-execution-form .stacked-row input,
                  .add-execution-form .stacked-row select { width: 100%; }
                  .add-execution-form .segmented { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0.32rem; }
                  .add-execution-form .segmented label { display: flex; gap: 0.35rem; align-items: center; min-width: 0; margin: 0; padding: 0.38rem; border: 1px solid rgba(148, 163, 184, 0.34); border-radius: 0.42rem; background: rgba(15, 23, 42, 0.72); }
                  .add-execution-form .segmented input[type='radio'],
                  .add-execution-form .segmented input[type='checkbox'] { flex: 0 0 auto; width: auto; margin: 0; }
                  .quick-log-presets { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); }
                  .quick-log-label { grid-column: 1 / -1; }
                  .quick-log-presets .compact-btn { width: 100%; }
                  .save-execution-btn { position: sticky; bottom: max(0.35rem, env(safe-area-inset-bottom)); width: 100%; margin-bottom: 0; box-shadow: 0 0 0 2px rgba(7, 13, 26, 0.82); }
                  .execution-list { display: grid; gap: 0.38rem; }
                  .execution-item { margin: 0 !important; padding: 0.42rem; border: 1px solid rgba(148, 163, 184, 0.34); border-radius: 0.5rem; background: rgba(15, 23, 42, 0.72); }
                  .js-exec-view { align-items: flex-start !important; flex-wrap: wrap !important; }
                  .execution-text { flex: 1 1 100% !important; white-space: normal !important; overflow: visible !important; text-overflow: clip !important; }
                  .execution-row-actions { flex: 1 1 100%; width: 100%; padding-top: 0.32rem; border-top: 1px solid rgba(148, 163, 184, 0.22); }
                  .execution-row-actions .compact-btn { flex: 1 1 0; min-height: 2.45rem; }
                  .execution-row-actions .danger { flex: 0 0 36%; margin-left: auto; }
                  .execution-edit-meta { display: grid !important; grid-template-columns: 1fr; gap: 0.38rem; overflow-x: visible !important; width: 100%; }
                  .execution-edit-meta label,
                  .execution-edit-meta input { width: 100%; min-width: 0; }
                  .js-set-row { display: grid !important; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0.35rem !important; align-items: end !important; overflow-x: visible !important; }
                  .js-set-row select,
                  .js-set-row input { width: 100% !important; min-width: 0; }
                  .js-set-weight,
                  .js-remove-set { grid-column: 1 / -1; }
                  .session-exercise > header { align-items: stretch; flex-direction: column; }
                  .session-exercise > header label { width: 100%; }
                  .session-block-nav { grid-template-columns: 1fr; }
                  .session-block-peek-openers { width: 100%; }
                  .session-block-nav .js-session-skip-block { width: 100%; }
                  .session-block-actions { display: grid; grid-template-columns: 1fr; }
                  .session-block-actions button { width: 100%; }
                  .session-block-peek { width: 100%; max-width: 100%; max-height: 88vh; margin: auto 0 0; border-radius: 0.7rem 0.7rem 0 0; }
                  .session-block-peek > article { max-height: 88vh; }
                  .session-block-peek-header { align-items: stretch; flex-direction: column; }
                  .session-block-peek-header button { width: 100%; }
                  .session-block-peek-actions { grid-template-columns: repeat(2, minmax(0, 1fr)); }
                  .session-block-peek-actions .js-session-block-peek-close { grid-column: 1 / -1; grid-row: 1; }
                  .planned-session-resume-item { grid-template-columns: 1fr; }
                  .planned-session-resume-item .compact-btn { width: 100%; }
                  .session-set-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
                  .session-entry-primary { grid-template-columns: repeat(3, minmax(0, 1fr)); }
                  .session-entry-weight { grid-column: 1 / -1; }
                  .session-entry-primary input,
                  .session-entry-primary select { min-height: 2.75rem; font-size: 1rem; }
                  .session-entry-more > summary { min-height: 2.9rem; }
                  .session-entry-options .segmented { grid-template-columns: repeat(2, minmax(0, 1fr)); }
                  .session-entry-options .stacked-row { align-items: stretch; }
                  .session-entry-options .stacked-row > label { flex: 1 1 8rem; min-width: 0; }
                  .session-entry-options input,
                  .session-entry-options select,
                  .session-entry-options button { width: 100%; }
                  .save-workout-session-btn { bottom: max(0.35rem, env(safe-area-inset-bottom)); width: 100%; }
                }
                .is-hidden { display: none; }
            """;

  private WebHtml() {}

  /** Wraps page body markup in a shared themed layout shell. */
  static String wrapPage(String title, String body) {
    return PAGE_TEMPLATE.formatted(
        escapeHtml(title),
        BASE_STYLES,
        body,
        ClasspathText.script("page-actions") + ClasspathText.script("service-worker-registration"));
  }

  /** Escapes unsafe HTML characters for safe interpolation into attributes and text nodes. */
  static String escapeHtml(String value) {
    if (value == null) {
      return "";
    }
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;");
  }
}
