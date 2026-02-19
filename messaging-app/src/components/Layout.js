import React, { useState } from 'react';
import Chats from './Chats';
import Messages from './Messages';
import './Layout.css';

const Layout = () => {
    const [selectedChat, setSelectedChat] = useState(null);
    const [currentUser, setCurrentUser] = useState(() => {
        const user = sessionStorage.getItem('user');
        try {
            return user ? JSON.parse(user) : null;
        } catch (e) {
            console.error('Error parsing user from sessionStorage:', e);
            return null;
        }
    });

    const handleChatSelect = (chat) => {
        setSelectedChat(chat);
    };

    return (
        <div className="layout-container">
            <Chats onChatSelect={handleChatSelect} />
            {selectedChat && (
                <Messages chat={selectedChat} currentUser={currentUser} />
            )}
        </div>
    );
};

export default Layout; 