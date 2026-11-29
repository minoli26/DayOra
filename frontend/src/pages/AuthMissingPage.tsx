/** Placeholder shown only when the auth feature (E01) is not part of the build yet. */
export function AuthMissingPage() {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center gap-2 px-4 text-center">
      <img src="/favicon.svg" alt="" className="h-12 w-12" />
      <h1 className="text-xl font-semibold">DayOra</h1>
      <p className="max-w-sm text-sm text-muted">
        The platform shell is running. Sign-in arrives with the authentication module (E01).
      </p>
    </div>
  );
}
