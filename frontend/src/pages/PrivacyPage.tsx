export function PrivacyPage() {
  return (
    <article className="mx-auto max-w-3xl space-y-6 rounded-xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
      <div className="space-y-2">
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Privacy &amp; Data Retention
        </h1>
        <p className="text-sm text-slate-600">
          Settlr is built to reconcile your CSV exports with minimal data exposure and automatic
          cleanup.
        </p>
      </div>

      <section className="space-y-2 text-sm text-slate-700">
        <h2 className="text-base font-semibold text-slate-900">What we store</h2>
        <p>
          When you run a reconciliation, Settlr temporarily stores the parsed payment rows, order
          rows, and match results under a random session UUID so you can filter, resolve, and export
          exceptions.
        </p>
      </section>

      <section className="space-y-2 text-sm text-slate-700">
        <h2 className="text-base font-semibold text-slate-900">How long it is kept</h2>
        <p>
          Every reconciliation session expires automatically after <strong>24 hours</strong>, and a
          scheduled background job permanently deletes expired sessions and all child rows. You can
          also click <strong>Delete my data now</strong> on the results dashboard to erase your
          session immediately.
        </p>
      </section>

      <section className="space-y-2 text-sm text-slate-700">
        <h2 className="text-base font-semibold text-slate-900">Security practices</h2>
        <ul className="list-disc space-y-1 pl-5">
          <li>No user accounts, passwords, or third-party bank/e-wallet API connections.</li>
          <li>
            Sessions are isolated by random UUIDs; Settlr never exposes a public list of sessions.
          </li>
          <li>Application logs record only session IDs and row counts — never names or amounts.</li>
          <li>Exported CSV files sanitize formula prefixes to protect against CSV injection.</li>
        </ul>
      </section>
    </article>
  );
}
