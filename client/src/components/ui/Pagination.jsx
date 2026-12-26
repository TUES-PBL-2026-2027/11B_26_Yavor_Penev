import { ChevronLeft, ChevronRight } from 'lucide-react';
import Button from './Button.jsx';
import styles from './ui.module.css';

export default function Pagination({ page, size, totalPages, totalElements, onPageChange }) {
    const first = page * size + 1;
    const range =
        first <= totalElements
            ? `${first}–${Math.min((page + 1) * size, totalElements)} of ${totalElements}`
            : '0 results on this page';
    return (
        <div className={styles.pagination}>
            <span>{totalElements ? range : '0 results'}</span>
            <div>
                <Button
                    variant="secondary"
                    small
                    iconOnly
                    disabled={page === 0}
                    onClick={() => onPageChange(Math.max(0, Math.min(page - 1, totalPages - 1)))}
                    aria-label="Previous page"
                >
                    <ChevronLeft strokeWidth={1.85} size={17} />
                </Button>
                <span>
                    Page {totalPages ? Math.min(page + 1, totalPages) : 0} of {totalPages}
                </span>
                <Button
                    variant="secondary"
                    small
                    iconOnly
                    disabled={page + 1 >= totalPages}
                    onClick={() => onPageChange(page + 1)}
                    aria-label="Next page"
                >
                    <ChevronRight strokeWidth={1.85} size={17} />
                </Button>
            </div>
        </div>
    );
}
