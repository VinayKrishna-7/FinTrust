import React, { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  Landmark, Home, Wallet, ArrowLeftRight, ArrowDownUp,
  List, FileText, Bell, User, Shield, LogOut, Sun, Moon
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import api from '../api/axiosClient';

export default function Layout() {
  const { user, logout, isStaff } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const [unreadCount, setUnreadCount] = useState(0);

  useEffect(() => {
    let active = true;
    api.get('/notifications/unread-count')
      .then((res) => { if (active) setUnreadCount(res.data.unreadCount || 0); })
      .catch(() => {});
    return () => { active = false; };
  }, []);

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <Link to="/" className="brand">
          <div className="brand-mark"><Landmark size={17} /></div>
          <span>FinTrust</span>
        </Link>

        <nav className="nav-links">
          <NavLink to="/" end className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
            <Home size={16} /> Home
          </NavLink>
          <NavLink to="/accounts" className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
            <Wallet size={16} /> Accounts
          </NavLink>
          <NavLink to="/transfer" className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
            <ArrowLeftRight size={16} /> Transfer
          </NavLink>
          <NavLink to="/deposit-withdraw" className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
            <ArrowDownUp size={16} /> Deposit &amp; Withdraw
          </NavLink>

          <div className="nav-section">Activity</div>
          <NavLink to="/transactions" className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
            <List size={16} /> Transactions
          </NavLink>
          <NavLink to="/statements" className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
            <FileText size={16} /> Statements
          </NavLink>
          <NavLink to="/notifications" className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
            <Bell size={16} /> Notifications
            {unreadCount > 0 && <span className="nav-badge">{unreadCount}</span>}
          </NavLink>
          <NavLink to="/profile" className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
            <User size={16} /> Profile
          </NavLink>

          {isStaff && (
            <>
              <div className="nav-section">Administration</div>
              <NavLink to="/admin" className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
                <Shield size={16} /> Admin Panel
              </NavLink>
            </>
          )}
        </nav>

        <div className="sidebar-footer">
          <div style={{ display: 'flex', alignItems: 'center', gap: 9, minWidth: 0 }}>
            <div className="user-avatar">{(user?.username || 'FT').slice(0, 2).toUpperCase()}</div>
            <div style={{ minWidth: 0 }}>
              <div style={{ fontSize: 13, fontWeight: 600, overflow: 'hidden', textOverflow: 'ellipsis' }}>
                {user?.username}
              </div>
              <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                {user?.roles?.map((r) => r.replace('ROLE_', '').toLowerCase()).join(', ')}
              </div>
            </div>
          </div>
          <button
            onClick={handleLogout}
            className="btn btn-secondary btn-sm"
            title="Sign out"
          >
            <LogOut size={14} />
          </button>
        </div>
      </aside>

      <div className="main-area">
        <header className="topbar">
          <span style={{ fontSize: 13, color: 'var(--text-muted)' }}>
            FinTrust Personal &amp; Business Banking
          </span>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <button
              type="button"
              onClick={toggleTheme}
              className="btn btn-secondary btn-sm"
              title={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'}
            >
              {theme === 'dark' ? <Sun size={14} /> : <Moon size={14} />}
              {theme === 'dark' ? 'Light' : 'Dark'}
            </button>
            <Link to="/transfer" className="btn btn-primary btn-sm">
              New Transfer
            </Link>
          </div>
        </header>
        <main className="content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
