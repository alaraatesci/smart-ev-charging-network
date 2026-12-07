/** Visible placeholder for screens owned by another team member. Replace the route element, not this file. */
export function IntegrationPlaceholder({ title, owner, children }) {
  return (
    <section>
      <h1>{title}</h1>
      <div className="card placeholder" role="note">
        <p>
          <strong>Integration point.</strong> This screen is owned by {owner} and is not implemented in the
          Station module.
        </p>
        {children}
      </div>
    </section>
  )
}
