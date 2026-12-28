import styles from './ui.module.css';

export default function PageHeader({ title, description, action }) {
    return (
        <header className={styles.pageHeader}>
            <div>
                <h1>{title}</h1>
                {description && <p>{description}</p>}
            </div>
            {action}
        </header>
    );
}
