import React from 'react';
import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import Layout from './components/Layout';
import Login from './components/Login';
import Signup from './components/Signup';
import Navbar from './components/Navbar';
import AccountSettings from './components/AccountSettings';
import Profile from './components/Profile';
import './App.css';

function App() {
    return (
        <Router>
            <div className="App">
                <Navbar />
                <Routes>
                    <Route path="/login" element={<Login />} />
                    <Route path="/signup" element={<Signup />} />
                    <Route path="/chats" element={<Layout />} />
                    <Route path="/settings" element={<AccountSettings />} />
                    <Route path="/profile" element={<Profile />} />
                    <Route path="/" element={<Navigate to="/chats" replace />} />
                </Routes>
            </div>
        </Router>
    );
}

export default App;
