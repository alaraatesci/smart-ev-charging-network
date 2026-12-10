import { Link } from 'react-router'

export default function NotFoundPage() {
  return (
    <section>
      <h1>Page not found</h1>
      <p>
        The page you requested does not exist. <Link to="/stations">Browse charging stations</Link>.
      </p>
    </section>
  )
}
