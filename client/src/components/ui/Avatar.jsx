import { useEffect, useRef } from 'react';
import { useQuery } from '@tanstack/react-query';
import { profileService } from '../../services/profileService.js';
import styles from './ui.module.css';

export default function Avatar({ name = '', url, large = false }) {
    const imageRef = useRef(null);
    const { data: blob } = useQuery({
        queryKey: ['avatar', url],
        queryFn: ({ signal }) => profileService.avatar(url, signal),
        enabled: Boolean(url),
        staleTime: 300000,
        retry: false
    });

    useEffect(() => {
        if (!blob || !imageRef.current) return;
        const src = URL.createObjectURL(blob);
        imageRef.current.src = src;
        return () => URL.revokeObjectURL(src);
    }, [blob]);

    const initials =
        name
            .trim()
            .split(/\s+/)
            .slice(0, 2)
            .map(part => part.charAt(0).toUpperCase())
            .join('') || 'U';
    return (
        <span className={`${styles.avatar} ${large ? styles.avatarLarge : ''}`} aria-label={name || 'Profile picture'}>
            {blob ? <img ref={imageRef} alt="" /> : initials}
        </span>
    );
}
