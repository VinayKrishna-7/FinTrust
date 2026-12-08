import React, { useEffect, useState } from 'react';
import api from '../api/axiosClient';
import { useAuth } from '../context/AuthContext';
import StatusBadge from '../components/StatusBadge';

export default function AdminDashboardPage() {
  const { user } = useAuth();
  const isAdmin = user?.roles?.includes('ROLE_ADMIN');

  const [tab, setTab] = useState('accounts');
  const [customers, setCustomers] = useState([]);
  const [accounts, setAccounts] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [auditLogs, setAuditLogs] = useState([]);
  const [message, setMessage] = useState('');

  const loadAll = async () => {
    const [cRes, aRes, tRes] = await Promise.all([
      api.get('/admin/customers?size=50'),
      api.get('/admin/accounts?size=50'),
      api.get('/admin/transactions?size=50'),
    ]);
    setCustomers(cRes.data?.content || []);
    setAccounts(aRes.data?.content || []);
    setTransactions(tRes.data?.content || []);

    if (isAdmin) {
      const logRes = await api.get('/admin/audit-logs?size=50');
      setAuditLogs(logRes.data?.content || []);
    }
  };

  useEffect(() => { loadAll(); }, []);

  const changeAccountStatus = async (accountNumber, status) => {
    setMessage('');
    await api.patch(`/admin/accounts/${accountNumber}/status`, {
      status,
      reason: `Updated by ${user.username}`,
    });
    setMessage(`Account ${accountNumber} status set to ${status}.`);
    await loadAll();
  };

  const totalAssets = accounts.reduce((sum, a) => sum + Number(a.balance || 0), 0);

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Admin Panel</h1>
          <p className="page-subtitle">Manage customers, account statuses, transactions, and audit logs</p>
        </div>
      </div>

      <div className="grid grid-3" style={{ marginBottom: 20 }}>
        <div className="card">
          <div className="stat-label">Total Deposits</div>
          <div className="stat-value">
            ${totalAssets.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
          </div>
        </div>
        <div className="card">
          <div className="stat-label">Customers</div>
          <div className="stat-value">{customers.length}</div>
        </div>
        <div className="card">
          <div className="stat-label">Accounts</div>
          <div className="stat-value">{accounts.length}</div>
        </div>
      </div>

      {message && <div className="alert alert-success">{message}</div>}

      <div className="tabs">
        <button className={`tab-btn ${tab === 'accounts' ? 'active' : ''}`} onClick={() => setTab('accounts')}>
          Accounts ({accounts.length})
        </button>
        <button className={`tab-btn ${tab === 'customers' ? 'active' : ''}`} onClick={() => setTab('customers')}>
          Customers ({customers.length})
        </button>
        <button className={`tab-btn ${tab === 'transactions' ? 'active' : ''}`} onClick={() => setTab('transactions')}>
          Transactions ({transactions.length})
        </button>
        {isAdmin && (
          <button className={`tab-btn ${tab === 'audit' ? 'active' : ''}`} onClick={() => setTab('audit')}>
            Audit Logs ({auditLogs.length})
          </button>
        )}
      </div>

      <div className="card" style={{ padding: 0, overflow: 'hidden' }}>
        {tab === 'accounts' && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Account #</th>
                  <th>Owner</th>
                  <th>Type</th>
                  <th style={{ textAlign: 'right' }}>Balance</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {accounts.map((a) => (
                  <tr key={a.id}>
                    <td className="mono"><strong>{a.accountNumber}</strong></td>
                    <td>{a.ownerName}</td>
                    <td>{a.accountType}</td>
                    <td className="tabular" style={{ textAlign: 'right' }}>${Number(a.balance).toFixed(2)}</td>
                    <td><StatusBadge status={a.status} /></td>
                    <td style={{ display: 'flex', gap: 6 }}>
                      {a.status !== 'ACTIVE' && a.status !== 'CLOSED' && (
                        <button className="btn btn-primary btn-sm" onClick={() => changeAccountStatus(a.accountNumber, 'ACTIVE')}>
                          Activate
                        </button>
                      )}
                      {a.status === 'ACTIVE' && (
                        <button className="btn btn-secondary btn-sm" onClick={() => changeAccountStatus(a.accountNumber, 'FROZEN')}>
                          Freeze
                        </button>
                      )}
                      {a.status !== 'CLOSED' && (
                        <button className="btn btn-danger btn-sm" onClick={() => changeAccountStatus(a.accountNumber, 'CLOSED')}>
                          Close
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {tab === 'customers' && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Username</th>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Phone</th>
                  <th>KYC</th>
                </tr>
              </thead>
              <tbody>
                {customers.map((c) => (
                  <tr key={c.id}>
                    <td className="mono">#{c.id}</td>
                    <td>{c.username}</td>
                    <td>{c.firstName} {c.lastName}</td>
                    <td>{c.email}</td>
                    <td>{c.phone}</td>
                    <td><StatusBadge status={c.kycVerified ? 'ACTIVE' : 'PENDING'} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {tab === 'transactions' && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Date</th>
                  <th>Reference</th>
                  <th>Account</th>
                  <th>Type</th>
                  <th style={{ textAlign: 'right' }}>Amount</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {transactions.map((t) => (
                  <tr key={t.id}>
                    <td>{new Date(t.createdAt).toLocaleString()}</td>
                    <td className="mono">{t.referenceNumber}</td>
                    <td className="mono">{t.accountNumber}</td>
                    <td><StatusBadge status={t.transactionType} /></td>
                    <td className="tabular" style={{ textAlign: 'right' }}>${Number(t.amount).toFixed(2)}</td>
                    <td><StatusBadge status={t.status} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {tab === 'audit' && isAdmin && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Timestamp</th>
                  <th>User</th>
                  <th>Action</th>
                  <th>Target</th>
                  <th>Details</th>
                </tr>
              </thead>
              <tbody>
                {auditLogs.map((l) => (
                  <tr key={l.id}>
                    <td>{new Date(l.createdAt).toLocaleString()}</td>
                    <td>{l.actorUsername}</td>
                    <td><StatusBadge status={l.action} /></td>
                    <td className="mono">{l.entityType} ({l.entityId})</td>
                    <td>{l.details}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
