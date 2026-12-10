import { Link } from 'react-router';
import { EmptyState } from '../components/Feedback';

export default function NotFoundPage() {
  return (
    <EmptyState icon="signpost-split" title="Página no encontrada">
      <Link to="/">Volver al inicio</Link>
    </EmptyState>
  );
}
