import React from 'react';
import { useNavigate, Link } from 'react-router-dom';
import './Navbar.css';

const Navbar = () => {
    const navigate = useNavigate();
    const user = JSON.parse(sessionStorage.getItem('user') || 'null');

    const handleLogout = () => {
        sessionStorage.removeItem('user');
        navigate('/login');
    };

    return (
        <nav className="navbar">
            {user ? (
                <>
                    <Link to="/chats" className="nav-link">Chats</Link>
                    <Link to="/profile" className="nav-link">Profile</Link>
                    <Link to="/settings" className="nav-link">Settings</Link>
                    <button onClick={handleLogout} className="logout-button">Logout</button>
                </>
            ) : (
                <>
                    <Link to="/login" className="nav-link">Login</Link>
                    <Link to="/signup" className="nav-link">Sign Up</Link>
                </>
            )}
        </nav>
    );
};

export default Navbar;
