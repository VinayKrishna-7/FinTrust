import React, { useEffect, useState } from 'react';
import api from '../api/axiosClient';
import StatusBadge from '../components/StatusBadge';

export default function NotificationsPage() {
  const [items, setItems] = useState([]);

  const load = () => {
    api.get('/notifications?size=30').then((res) => setItems(res.data?.content || []));
  };

  useEffect(() => { load(); }, []);

  const markRead = async (id) => {
    await api.patch(`/notifications/${id}/read`);
    load();
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Notifications</h1>
          <p className="page-subtitle">Account alerts and transaction confirmations</p>
        </div>
      </div>

      <div className="card">
        {items.length === 0 ? (
          <p style={{ color: 'var(--text-muted)' }}>No notifications yet.</p>
        ) : (
          <div style={{ display: 'grid', gap: 10 }}>
            {items.map((n) => (
              <div
                key={n.id}
                style={{
                  padding: 13,
                  borderRadius: 6,
                  border: '1px solid var(--border)',
                  background: n.read ? 'var(--surface)' : 'var(--surface-subtle)',
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  gap: 12,
                }}
              >
                <div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 4 }}>
                    <StatusBadge status={n.notificationType} />
                    <strong>{n.title}</strong>
                    <span style={{ fontSize: 12, color: 'var(--text-muted)' }}>
                      {new Date(n.createdAt).toLocaleString()}
                    </span>
                  </div>
                  <div style={{ fontSize: 13.5, color: 'var(--text-secondary)' }}>{n.message}</div>
                </div>
                {!n.read && (
                  <button className="btn btn-secondary btn-sm" onClick={() => markRead(n.id)}>
                    Mark read
                  </button>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
