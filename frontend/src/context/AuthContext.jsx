import React, { createContext, useContext, useState } from 'react';
import api from '../api/axiosClient';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const saved = localStorage.getItem('fintrust_user');
    return saved ? JSON.parse(saved) : null;
  });

  const saveSession = (data) => {
    const userObj = {
      userId: data.userId,
      username: data.username,
      email: data.email,
      roles: data.roles || [],
    };
    localStorage.setItem('fintrust_token', data.token);
    localStorage.setItem('fintrust_user', JSON.stringify(userObj));
    setUser(userObj);
  };

  const login = async (username, password) => {
    const { data } = await api.post('/auth/login', { username, password });
    saveSession(data);
    return data;
  };

  const register = async (payload) => {
    const { data } = await api.post('/auth/register', payload);
    saveSession(data);
    return data;
  };

  const logout = () => {
    localStorage.removeItem('fintrust_token');
    localStorage.removeItem('fintrust_user');
    setUser(null);
  };

  const isStaff = Boolean(
    user?.roles?.some((r) => r === 'ROLE_ADMIN' || r === 'ROLE_BANK_EMPLOYEE')
  );

  return (
    <AuthContext.Provider value={{ user, login, register, logout, isStaff }}>
      {children}
    </AuthContext.Provider>
  );
}

export const useAuth = () => useContext(AuthContext);
