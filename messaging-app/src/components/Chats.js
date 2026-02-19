import React, { useState, useEffect, useCallback, useMemo } from 'react';
import axios from 'axios';
import { useNavigate } from 'react-router-dom';
import './Chats.css';

// Add this formatter function at the top
const formatTime = (timestamp) => {
    if (!timestamp) return '';
    
    const date = new Date(timestamp);
    const now = new Date();
    const yesterday = new Date(now);
    yesterday.setDate(yesterday.getDate() - 1);
    
    // Format time as HH:mm
    const timeString = date.toLocaleTimeString('en-US', { 
        hour: '2-digit', 
        minute: '2-digit',
        hour12: true 
    });
    
    // If it's today, return just the time
    if (date.toDateString() === now.toDateString()) {
        return timeString;
    }
    
    // If it's yesterday, return "Yesterday"
    if (date.toDateString() === yesterday.toDateString()) {
        return 'Yesterday';
    }
    
    // If it's this year, return DD/MM
    if (date.getFullYear() === now.getFullYear()) {
        return date.toLocaleDateString('en-GB', { 
            day: '2-digit',
            month: '2-digit'
        });
    }
    
    // If it's older, return DD/MM/YY
    return date.toLocaleDateString('en-GB', { 
        day: '2-digit',
        month: '2-digit',
        year: '2-digit'
    });
};

// Create Chat Modal Component
const CreateChatModal = ({ show, onClose, onSubmit, users, currentUser }) => {
    const [form, setForm] = useState({
        name: '',
        isGroup: false,
        memberUsernames: ''
    });
    const [searchTerm, setSearchTerm] = useState('');
    const [selectedUsers, setSelectedUsers] = useState([]);

    if (!show) return null;

    const filteredUsers = searchTerm.trim() === '' ? [] : users
        .filter(user => user.username !== currentUser?.username)
        .filter(user => {
            const search = searchTerm.toLowerCase();
            const username = user.username.toLowerCase();
            
            // Split search term into characters for progressive matching
            const searchChars = search.split('');
            let currentIndex = 0;
            
            // Check if characters appear in sequence in the username
            for (let char of searchChars) {
                const charIndex = username.indexOf(char, currentIndex);
                if (charIndex === -1) return false;
                currentIndex = charIndex + 1;
            }
            
            return true;
        })
        .sort((a, b) => {
            const aUsername = a.username.toLowerCase();
            const bUsername = b.username.toLowerCase();
            const search = searchTerm.toLowerCase();
            
            // Prioritize exact matches at the start
            const aStartsWith = aUsername.startsWith(search);
            const bStartsWith = bUsername.startsWith(search);
            
            if (aStartsWith && !bStartsWith) return -1;
            if (!aStartsWith && bStartsWith) return 1;
            
            // Then sort by username length (shorter names first)
            return aUsername.length - bUsername.length;
        });

    const handleUserSelect = (username) => {
        if (!form.isGroup) {
            // For direct messages, use the recipient's name as chat name
            const chatData = {
                name: username, // Use recipient's name as chat name
                isGroup: false,
                memberUsernames: `${username}, ${currentUser.username}` // Include both users
            };
            console.log('Creating direct chat:', {
                ...chatData,
                memberUsernames: chatData.memberUsernames.split(',').map(u => u.trim())
            });
            onSubmit(chatData);
            onClose();
            return;
        }

        // Group chat logic
        const currentMembers = form.memberUsernames
            ? form.memberUsernames.split(',').map(u => u.trim())
            : [];
        
        if (currentMembers.includes(username)) {
            const newMembers = currentMembers.filter(u => u !== username);
            setForm(prev => ({
                ...prev,
                memberUsernames: newMembers.join(', ')
            }));
            setSelectedUsers(prev => prev.filter(u => u !== username));
        } else {
            const newMembers = [...currentMembers, username].filter(Boolean);
            setForm(prev => ({
                ...prev,
                memberUsernames: newMembers.join(', ')
            }));
            setSelectedUsers(prev => [...prev, username]);
        }
    };

    const handleSubmit = (e) => {
        e.preventDefault();
        if (!form.isGroup) return; // Skip for direct messages as they're handled in handleUserSelect
        onSubmit(form);
        setForm({ name: '', isGroup: false, memberUsernames: '' });
        setSearchTerm('');
        setSelectedUsers([]);
        onClose();
    };

    return (
        <div className="modal-overlay">
            <div className="modal-container">
                <div className="modal-header">
                    <h3>{form.isGroup ? 'Create Group Chat' : 'Start New Chat'}</h3>
                </div>
                <form onSubmit={handleSubmit} className="modal-form">
                    <label className="checkbox-label">
                        <input
                            type="checkbox"
                            checked={form.isGroup}
                            onChange={(e) => {
                                setForm(prev => ({ 
                                    ...prev, 
                                    isGroup: e.target.checked,
                                    name: '',
                                    memberUsernames: ''
                                }));
                                setSelectedUsers([]);
                                setSearchTerm(''); // Reset search when switching modes
                            }}
                            className="checkbox"
                        />
                        Create Group Chat
                    </label>

                    {form.isGroup && (
                        <input
                            type="text"
                            value={form.name}
                            onChange={(e) => setForm(prev => ({ ...prev, name: e.target.value }))}
                            placeholder="Group Name"
                            className="input-field"
                            required
                        />
                    )}
                    
                    <div className="search-field">
                        <input
                            type="text"
                            value={searchTerm}
                            onChange={(e) => setSearchTerm(e.target.value)}
                            placeholder="Type to search users..."
                            className="input-field search-input"
                            autoFocus
                        />
                    </div>

                    <div className="user-list">
                        <h3>
                            {form.isGroup ? 'Select Group Members' : 'Select User to Chat With'}
                            {searchTerm.trim() && ` (${filteredUsers.length} found)`}
                        </h3>
                        <ul>
                            {searchTerm.trim() === '' ? (
                                <li className="no-results">Start typing to search users...</li>
                            ) : filteredUsers.length > 0 ? (
                                filteredUsers.map(user => (
                                    <li 
                                        key={user.username}
                                        onClick={() => handleUserSelect(user.username)}
                                        className={`
                                            ${selectedUsers.includes(user.username) ? 'selected' : ''}
                                            ${user.username.toLowerCase().startsWith(searchTerm.toLowerCase()) ? 'exact-match' : ''}
                                        `}
                                    >
                                        <span className="user-name">
                                            {user.username} ({user.isBot ? 'Bot' : 'Human'})
                                        </span>
                                        {selectedUsers.includes(user.username) && form.isGroup && (
                                            <span className="checkmark">✓</span>
                                        )}
                                    </li>
                                ))
                            ) : (
                                <li className="no-results">No users found</li>
                            )}
                        </ul>
                    </div>

                    {form.isGroup && (
                        <>
                            <div className="members-field">
                                <input
                                    type="text"
                                    value={form.memberUsernames}
                                    onChange={(e) => setForm(prev => ({ ...prev, memberUsernames: e.target.value }))}
                                    placeholder="Selected members will appear here"
                                    className="input-field"
                                    required
                                    readOnly
                                />
                                <small className="helper-text">
                                    Your username will be automatically added to the group
                                </small>
                            </div>

                            <div className="modal-buttons">
                                <button type="button" className="cancel-button" onClick={onClose}>
                                    Cancel
                                </button>
                                <button type="submit" className="submit-button">
                                    Create Group
                                </button>
                            </div>
                        </>
                    )}

                    {!form.isGroup && (
                        <div className="modal-buttons">
                            <button type="button" className="cancel-button" onClick={onClose}>
                                Cancel
                            </button>
                        </div>
                    )}
                </form>
            </div>
        </div>
    );
};

const Chats = ({ onChatSelect }) => {
    const [chats, setChats] = useState([]);
    const [users, setUsers] = useState([]);
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(true);
    const [showCreateModal, setShowCreateModal] = useState(false);
    const [activeChat, setActiveChat] = useState(null);
    const navigate = useNavigate();
    
    const currentUser = useMemo(() => {
        const user = sessionStorage.getItem('user');
        try {
            return user ? JSON.parse(user) : null;
        } catch (e) {
            console.error('Error parsing user from sessionStorage:', e);
            return null;
        }
    }, []);

    const axiosInstance = useMemo(() => {
        return axios.create({
            baseURL: 'http://localhost:8080',
            headers: { 'Content-Type': 'application/json' },
            withCredentials: true
        });
    }, []);

    const verifySession = useCallback(async () => {
        if (!currentUser?.username) {
            console.log('No current user, redirecting to login');
            navigate('/login');
            return false;
        }

        try {
            console.log('Verifying session for user:', currentUser.username);
            const response = await axiosInstance.get(`/users/check-session?username=${encodeURIComponent(currentUser.username)}`);
            console.log('Session verification response:', response.data);
            return true;
        } catch (error) {
            console.error('Session verification failed:', error);
            sessionStorage.removeItem('user');
            navigate('/login');
            return false;
        }
    }, [currentUser, navigate, axiosInstance]);

    const fetchData = useCallback(async () => {
        if (!currentUser?.username) {
            console.log('No current user, redirecting to login');
            navigate('/login');
            return;
        }

        try {
            setLoading(true);
            setError('');

            console.log('Fetching chats for user:', currentUser.username);
            const [chatsResponse, usersResponse] = await Promise.all([
                axiosInstance.get(`/chats/user/${encodeURIComponent(currentUser.username)}`),
                axiosInstance.get('/users')
            ]);

            console.log('Received chats:', chatsResponse.data);
            console.log('Received users:', usersResponse.data);

            if (Array.isArray(chatsResponse.data)) {
                const validChats = chatsResponse.data.filter(chat => {
                    const isValid = chat && 
                        chat.id && 
                        chat.name && 
                        Array.isArray(chat.members) &&
                        chat.members.length > 0;
                    
                    if (!isValid) {
                        console.warn('Invalid chat data:', chat);
                    }
                    return isValid;
                });

                // Sort chats by most recent message timestamp
                const sortedChats = validChats.sort((a, b) => {
                    const timeA = a.lastMessageTime ? new Date(a.lastMessageTime).getTime() : 0;
                    const timeB = b.lastMessageTime ? new Date(b.lastMessageTime).getTime() : 0;
                    return timeB - timeA; // Sort in descending order (most recent first)
                });

                console.log('Filtered and sorted chats:', sortedChats);
                setChats(sortedChats);
            } else {
                console.error('Invalid chats data received:', chatsResponse.data);
                setChats([]);
            }

            if (Array.isArray(usersResponse.data)) {
                const validUsers = usersResponse.data.filter(user => {
                    const isValid = user && 
                        user.username && 
                        typeof user.isBot === 'boolean';
                    
                    if (!isValid) {
                        console.warn('Invalid user data:', user);
                    }
                    return isValid;
                });

                console.log('Filtered valid users:', validUsers);
                setUsers(validUsers);
            } else {
                console.error('Invalid users data received:', usersResponse.data);
                setUsers([]);
            }
        } catch (error) {
            console.error('Error fetching data:', error);
            const errorMessage = error.response?.data || 'Failed to load data';
            setError(errorMessage);
            
            if (error.response?.status === 401) {
                console.log('Unauthorized, clearing user data and redirecting to login');
                sessionStorage.removeItem('user');
                navigate('/login');
            }
        } finally {
            setLoading(false);
        }
    }, [currentUser, navigate, axiosInstance]);

    useEffect(() => {
        fetchData();

        // Set up periodic refresh with a longer interval
        const refreshInterval = setInterval(() => {
            // Only refresh if we're not showing the create modal
            if (!showCreateModal) {
                console.log('Refreshing chat data');
                fetchData();
            }
        }, 60000); // Refresh every 60 seconds instead of 30

        return () => clearInterval(refreshInterval);
    }, [fetchData, showCreateModal]);

    const handleCreateChat = async (formData) => {
        try {
            setError('');
            const membersList = formData.memberUsernames
                .split(',')
                .map(username => username.trim())
                .filter(Boolean);

            if (!membersList.includes(currentUser.username)) {
                membersList.push(currentUser.username);
            }

            const chatData = {
                name: formData.name,
                isGroup: formData.isGroup,
                members: membersList.map(username => ({ username }))
            };

            console.log('Creating chat with data:', {
                ...chatData,
                members: chatData.members.map(m => m.username)
            });

            const response = await axiosInstance.post('/chats/createChatWithMembers', chatData);
            console.log('Chat creation response:', response.data);

            // Add new chat at the beginning since it's the most recent
            setChats(prevChats => [response.data, ...prevChats]);
            setShowCreateModal(false);
        } catch (error) {
            console.error('Error creating chat:', error);
            setError(error.response?.data || 'Failed to create chat');
        }
    };

    const handleDelete = async (chatId, e) => {
        e.stopPropagation();
        if (!currentUser?.username) {
            navigate('/login');
            return;
        }

        try {
            await axiosInstance.delete(`/chats/${chatId}`);
            // Update the local state without a full refresh
            setChats(prevChats => prevChats.filter(chat => chat.id !== chatId));
            // If the deleted chat was active, clear the active chat
            if (activeChat?.id === chatId) {
                setActiveChat(null);
                onChatSelect?.(null);
            }
        } catch (error) {
            console.error('Error deleting chat:', error);
            setError('Failed to delete chat');
        }
    };

    const handleChatClick = (chat) => {
        console.log('Selected chat:', chat);
        console.log('Is group chat:', chat.isGroup);
        setActiveChat(chat);
        if (onChatSelect) {
            onChatSelect(chat);
        }
    };

    if (!currentUser?.username) {
        navigate('/login');
        return null;
    }

    if (loading) {
        return (
            <div className="chats-container">
                <div className="loading">Loading...</div>
            </div>
        );
    }

    return (
        <>
            <div className="chats-container">
                <div className="chats-header">
                    <h2>Chats</h2>
                    <button 
                        className="create-chat-button"
                        onClick={() => setShowCreateModal(true)}
                        title="Create New Chat"
                    >
                        +
                    </button>
                </div>
                
                {error && <div className="error-message">{error}</div>}
                
                <ul className="chats-list">
                    {chats && chats.length > 0 ? (
                        chats.map(chat => {
                            // Get the display name for direct messages
                            const displayName = !chat.isGroup 
                                ? chat.members.find(member => member.username !== currentUser.username)?.username || chat.name
                                : chat.name;

                            // Get the avatar letter
                            const avatarLetter = chat.isGroup 
                                ? 'G' 
                                : (displayName[0] || '').toUpperCase();

                            return (
                                <li 
                                    key={chat.id} 
                                    className={`chat-item ${activeChat?.id === chat.id ? 'active' : ''}`}
                                    onClick={() => handleChatClick(chat)}
                                >
                                    <div className="chat-avatar">
                                        {avatarLetter}
                                    </div>
                                    <div className="chat-info">
                                        <h3>{displayName}</h3>
                                        <p>{chat.lastMessage || 'No messages yet'}</p>
                                    </div>
                                    <button
                                        className="delete-chat-button"
                                        onClick={(e) => {
                                            e.stopPropagation();
                                            handleDelete(chat.id, e);
                                        }}
                                        title="Delete chat"
                                    />
                                </li>
                            );
                        })
                    ) : (
                        <li className="no-chats">No chats available</li>
                    )}
                </ul>
            </div>
            
            {showCreateModal && (
                <CreateChatModal
                    show={showCreateModal}
                    onClose={() => setShowCreateModal(false)}
                    onSubmit={handleCreateChat}
                    users={users}
                    currentUser={currentUser}
                />
            )}
        </>
    );
};

export default Chats;
