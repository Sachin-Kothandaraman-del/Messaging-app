import React, { useState, useEffect, useRef } from 'react';
import axios from 'axios';
import SockJS from 'sockjs-client';
import { Client } from '@stomp/stompjs';
import './Messages.css';

// Modal Component
const Modal = ({ show, onClose, title, content }) => {
    if (!show) return null;

    return (
        <div className="modal-overlay">
            <div className="modal-box">
                <h3>{title}</h3>
                <pre className="modal-content">{content}</pre>
                <button className="modal-close" onClick={onClose}>
                    Close
                </button>
            </div>
        </div>
    );
};

// Add the formatter function
const formatMessageTime = (timestamp) => {
    if (!timestamp) return '';
    
    const date = new Date(timestamp);
    return date.toLocaleTimeString('en-US', { 
        hour: '2-digit', 
        minute: '2-digit',
        hour12: true 
    });
};

const Messages = ({ chat, currentUser }) => {
    const [messages, setMessages] = useState([]);
    const [form, setForm] = useState({ messageText: '' });
    const [error, setError] = useState(null);
    const [modal, setModal] = useState({ show: false, title: '', content: '' });
    const [editingMessage, setEditingMessage] = useState(null);
    const [uploading, setUploading] = useState(false);
    const [wsConnected, setWsConnected] = useState(false);
    const fileInputRef = useRef(null);
    
    const messageEndRef = useRef(null);
    const wsClient = useRef(null);

    // Get display name for the chat
    const getChatDisplayName = () => {
        if (!chat) return 'Select a chat';
        if (chat.isGroup) return chat.name;
        
        // For direct chats, show the other user's name
        if (chat.members && Array.isArray(chat.members)) {
            const otherMember = chat.members.find(member => 
                member && member.username !== currentUser?.username
            );
            if (otherMember) {
                return otherMember.username;
            }
        }
        
        // Fallback to chat name or displayName
        return chat.displayName || chat.name || 'Chat';
    };

    // Scroll to the bottom when messages are updated
    const scrollToBottom = () => {
        if (messageEndRef.current) {
            messageEndRef.current.scrollIntoView({ behavior: 'smooth' });
        }
    };

    // Fetch messages
    useEffect(() => {
        if (chat?.id) {
            console.log('Fetching messages for chat:', chat);
            console.log('Is group chat:', chat.isGroup);
            setError(null);
            axios
                .get(`http://localhost:8080/messages/chat/${chat.name}`)
                .then((response) => {
                    console.log('Received messages:', response.data);
                    if (response.data) {
                        // Messages are already decrypted by the backend
                        // Filter out empty messages (allow messages with media)
                        const validMessages = response.data.filter(msg => 
                            (msg.messageText && msg.messageText.trim().length > 0) || msg.mediaUrl
                        );
                        console.log('Valid messages:', validMessages);
                        setMessages(validMessages);
                        scrollToBottom();
                    }
                })
                .catch((err) => {
                    console.error('Error fetching messages:', err);
                    if (err.response?.status !== 204) {
                        setError('Failed to fetch messages.');
                    }
                });
        }
    }, [chat?.id, chat?.name]);

    // WebSocket setup
    useEffect(() => {
        if (chat?.id) {
            console.log('Setting up WebSocket for chat:', chat);
            setError(null);
            setWsConnected(false);
            
            // Clean up previous connection if exists
            if (wsClient.current) {
                try {
                    wsClient.current.deactivate();
                } catch (e) {
                    console.warn('Error deactivating previous WebSocket:', e);
                }
            }
            
            const socketUrl = 'http://localhost:8080/ws';
            console.log('Creating WebSocket connection to:', socketUrl);
            
            const socket = new SockJS(socketUrl);
            
            socket.onopen = () => {
                console.log('SockJS connection opened');
            };
            
            socket.onclose = (event) => {
                console.log('SockJS connection closed:', event);
                setWsConnected(false);
            };
            
            socket.onerror = (error) => {
                console.error('SockJS connection error:', error);
                setWsConnected(false);
                setError('WebSocket connection error. Please check if the backend is running.');
            };
            
            wsClient.current = new Client({
                webSocketFactory: () => socket,
                reconnectDelay: 5000,
                heartbeatIncoming: 4000,
                heartbeatOutgoing: 4000,
                debug: (str) => {
                    if (str.includes('ERROR') || str.includes('error')) {
                        console.error('WebSocket:', str);
                    } else {
                        console.log('WebSocket:', str);
                    }
                },
                onConnect: (frame) => {
                    console.log('WebSocket STOMP connected successfully');
                    console.log('Connection frame:', frame);
                    setWsConnected(true);
                    setError(null);
                    
                    const subscriptionPath = `/topic/chat/${chat.name}`;
                    console.log('Subscribing to:', subscriptionPath);
                    
                    if (!wsClient.current) {
                        console.error('WebSocket client is null after connection');
                        return;
                    }
                    
                    const subscription = wsClient.current.subscribe(subscriptionPath, (message) => {
                        console.log('Received WebSocket message:', message);
                        const data = JSON.parse(message.body);
                        
                        // Handle message deletion
                        if (data.type === 'DELETE') {
                            setMessages(prevMessages => 
                                prevMessages.filter(msg => msg.id !== data.messageId)
                            );
                            return;
                        }
                        
                        
                        // Handle message updates and new messages
                        // Messages are already decrypted by the backend
                        if ((data.messageText && data.messageText.trim().length > 0) || data.mediaUrl) {
                            setMessages((prevMessages) => {
                                // Check if this is an update to an existing message
                                const messageIndex = prevMessages.findIndex(msg => msg.id === data.id);
                                if (messageIndex !== -1) {
                                    // Update existing message
                                    const updatedMessages = [...prevMessages];
                                    updatedMessages[messageIndex] = data;
                                    return updatedMessages;
                                }
                                
                                // Check for duplicates before adding new message
                                const isDuplicate = prevMessages.some(msg => 
                                    msg.id === data.id || 
                                    (msg.messageText === data.messageText && 
                                     msg.sender.id === data.sender.id &&
                                     Math.abs(new Date(msg.timestamp) - new Date(data.timestamp)) < 1000)
                                );
                                
                                if (isDuplicate) {
                                    return prevMessages;
                                }
                                return [...prevMessages, data];
                            });
                            scrollToBottom();
                        }
                    });
                    
                    console.log('Successfully subscribed to:', subscriptionPath);
                    console.log('Subscription object:', subscription);
                },
                onStompError: (frame) => {
                    console.error('STOMP broker reported error:', frame);
                    console.error('Error headers:', frame.headers);
                    console.error('Error body:', frame.body);
                    setWsConnected(false);
                    setError(`WebSocket STOMP error: ${frame.headers?.message || frame.body || 'Unknown error'}. Reconnecting...`);
                },
                onWebSocketError: (event) => {
                    console.error('WebSocket error event:', event);
                    setWsConnected(false);
                    setError('WebSocket connection error. Please check if the backend is running on port 8080.');
                },
                onDisconnect: () => {
                    console.log('WebSocket STOMP disconnected');
                    setWsConnected(false);
                }
            });
            
            try {
                console.log('Activating WebSocket client...');
                wsClient.current.activate();
                console.log('WebSocket client activation initiated');
                
                // Set a timeout to check if connection was established
                setTimeout(() => {
                    if (!wsConnected && wsClient.current) {
                        console.warn('WebSocket connection not established after 3 seconds');
                        if (wsClient.current.connected) {
                            console.log('WebSocket is actually connected, updating state');
                            setWsConnected(true);
                        } else {
                            console.error('WebSocket connection failed');
                            setError('WebSocket connection timeout. Please check if the backend is running.');
                        }
                    }
                }, 3000);
            } catch (error) {
                console.error('Error activating WebSocket:', error);
                setWsConnected(false);
                setError('Failed to connect to WebSocket. Please refresh the page.');
            }

            // Set up periodic connection health check
            const healthCheckInterval = setInterval(() => {
                if (wsClient.current) {
                    const isActuallyConnected = wsClient.current.connected === true;
                    if (isActuallyConnected && !wsConnected) {
                        console.log('Connection health check: WebSocket is connected, updating state');
                        setWsConnected(true);
                    } else if (!isActuallyConnected && wsConnected) {
                        console.warn('Connection health check: WebSocket appears disconnected');
                        setWsConnected(false);
                        // Try to reconnect
                        if (!wsClient.current.active) {
                            console.log('Attempting to reconnect from health check...');
                            try {
                                wsClient.current.activate();
                            } catch (e) {
                                console.error('Health check reconnection failed:', e);
                            }
                        }
                    }
                }
            }, 5000); // Check every 5 seconds

            return () => {
                clearInterval(healthCheckInterval);
                if (wsClient.current) {
                    console.log('Deactivating WebSocket');
                    setWsConnected(false);
                    try {
                        wsClient.current.deactivate();
                    } catch (error) {
                        console.error('Error deactivating WebSocket:', error);
                    }
                }
            };
        }
    }, [chat?.id, chat?.name]);

    const handleDeleteMessage = async (messageId) => {
        try {
            console.log('Deleting message:', messageId);
            console.log('Current user:', currentUser);
            
            const response = await axios.delete(`http://localhost:8080/messages/${messageId}`, {
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': `Bearer ${currentUser.username}`
                }
            });
            
            if (response.status === 200) {
                setMessages(prevMessages => prevMessages.filter(msg => msg.id !== messageId));
                console.log('Message deleted successfully');
                
                // Notify other users through WebSocket
                if (wsClient.current && wsClient.current.connected) {
                    wsClient.current.publish({
                        destination: `/app/chat.deleteMessage`,
                        body: JSON.stringify({
                            messageId: messageId,
                            chatId: chat.id,
                            username: currentUser.username
                        })
                    });
                }
            }
        } catch (err) {
            console.error('Error deleting message:', err);
            setError(err.response?.data || 'Failed to delete message');
            setTimeout(() => setError(null), 3000);
        }
    };

    const handleEditMessage = (message) => {
        console.log('Current user:', currentUser);
        console.log('Message sender:', message.sender);
        
        if (message.sender.username !== currentUser.username) {
            setError("You can only edit your own messages");
            setTimeout(() => setError(null), 3000);
            return;
        }
        setEditingMessage(message);
        setForm({ messageText: message.messageText });
    };

    const handleUpdateMessage = async () => {
        if (!editingMessage || !form.messageText.trim()) return;

        try {
            console.log('Updating message:', editingMessage.id);
            console.log('Current user:', currentUser);
            console.log('Message sender:', editingMessage.sender);
            
            const response = await axios.put(
                `http://localhost:8080/messages/${editingMessage.id}`,
                { 
                    messageText: form.messageText.trim(),
                    chat: editingMessage.chat,
                    sender: {
                        id: currentUser.id,
                        username: currentUser.username
                    }
                },
                {
                    headers: {
                        'Content-Type': 'application/json',
                        'Authorization': `Bearer ${currentUser.username}`
                    }
                }
            );
            
            if (response.status === 200) {
                const updatedMessage = response.data;
                setMessages(prevMessages => 
                    prevMessages.map(msg => 
                        msg.id === editingMessage.id ? updatedMessage : msg
                    )
                );
                setEditingMessage(null);
                setForm({ messageText: '' });
                console.log('Message updated successfully');
            }
        } catch (err) {
            console.error('Error updating message:', err);
            setError(err.response?.data || 'Failed to update message');
            setTimeout(() => setError(null), 3000);
        }
    };

    const handleFileUpload = async (e) => {
        const file = e.target.files[0];
        if (!file) return;

        setUploading(true);
        try {
            const formData = new FormData();
            formData.append('file', file);
            formData.append('chatId', chat.id);
            formData.append('senderId', currentUser.id);

            const uploadResponse = await axios.post('http://localhost:8080/api/files/upload', formData, {
                headers: { 'Content-Type': 'multipart/form-data' }
            });

            if (uploadResponse.data) {
                const messagePayload = {
                    chat: { id: chat.id, name: chat.name },
                    sender: { 
                        id: currentUser.id,
                        username: currentUser.username 
                    },
                    messageText: form.messageText || '',
                    mediaUrl: uploadResponse.data.url,
                    mediaType: uploadResponse.data.mediaType,
                    timestamp: new Date().toISOString()
                };

                if (wsClient.current && wsConnected) {
                    try {
                        wsClient.current.publish({
                            destination: '/app/chat.sendMessage',
                            body: JSON.stringify(messagePayload)
                        });
                        setForm({ messageText: '' });
                    } catch (publishError) {
                        console.error('Error publishing file message:', publishError);
                        setWsConnected(false);
                        setError('Failed to send file. WebSocket connection lost.');
                    }
                } else {
                    setError('WebSocket is not connected. Please refresh the page.');
                }
            }
        } catch (error) {
            console.error('Error uploading file:', error);
            setError('Failed to upload file');
            setTimeout(() => setError(null), 3000);
        } finally {
            setUploading(false);
            if (fileInputRef.current) {
                fileInputRef.current.value = '';
            }
        }
    };

    // Update the message submission to use authentication as well
    const handleSubmitMessage = async (e) => {
        e.preventDefault();
        console.log('handleSubmitMessage called');
        const trimmedMessage = form.messageText.trim();
        console.log('Trimmed message:', trimmedMessage);
        
        if (!trimmedMessage && !uploading) {
            console.log('Message is empty, returning');
            return;
        }

        if (editingMessage) {
            console.log('Editing message, calling handleUpdateMessage');
            await handleUpdateMessage();
            return;
        }

        try {
            // First, check for toxicity before sending to backend
            console.log('Starting toxicity check...');
            try {
                console.log('Checking toxicity for message:', trimmedMessage);
                // Use same-origin URL so dev server proxies to toxicity server (avoids CORS)
                const toxicityApiUrl = '/toxicity-api/predict';
                console.log('Sending request to:', toxicityApiUrl);
                
                const requestPayload = {
                    text: trimmedMessage
                };
                console.log('Request payload:', requestPayload);
                
                const toxicityResponse = await axios.post(
                    toxicityApiUrl, 
                    requestPayload,
                    {
                        headers: {
                            'Content-Type': 'application/json',
                            'Accept': 'application/json'
                        },
                        timeout: 10000, // 10 second timeout
                        withCredentials: false
                    }
                );
                
                console.log('Toxicity API response status:', toxicityResponse.status);
                console.log('Toxicity API response data:', toxicityResponse.data);

                if (toxicityResponse.data.label === "Toxic comment detected!") {
                    // Create explanation text with Lime explanation
                    const probability = toxicityResponse.data.probability;
                    let explanationText = `Toxicity Probability: ${probability}\n\n`;
                    
                    if (toxicityResponse.data.explanation && Array.isArray(toxicityResponse.data.explanation)) {
                        explanationText += "Toxic words and their scores:\n";
                        toxicityResponse.data.explanation.forEach(([word, score]) => {
                            explanationText += `${word}: ${parseFloat(score).toFixed(2)}\n`;
                        });
                    } else if (toxicityResponse.data.explanation) {
                        explanationText += `Explanation: ${JSON.stringify(toxicityResponse.data.explanation, null, 2)}`;
                    }

                    setModal({
                        title: "Toxic Content Detected",
                        content: explanationText,
                        show: true
                    });
                    // Don't send message to backend
                    return;
                }
            } catch (toxicityError) {
                // Log detailed error information
                console.error('Toxicity check failed:', toxicityError);
                if (toxicityError.response) {
                    // Server responded with error status
                    console.error('Toxicity API error response:', {
                        status: toxicityError.response.status,
                        statusText: toxicityError.response.statusText,
                        data: toxicityError.response.data
                    });
                    // If server responded, it means it's running but had an error
                    // Allow message through but show warning
                    console.warn('Toxicity API returned error, allowing message through');
                } else if (toxicityError.request) {
                    // Request was made but no response received - server might be down
                    console.error('Toxicity API no response - server may be down:', {
                        message: toxicityError.message,
                        code: toxicityError.code
                    });
                    // Allow message through if toxicity server is unavailable
                    console.warn('Toxicity server unavailable, allowing message through');
                    setError('Toxicity check service is unavailable. Message will be sent without toxicity check.');
                    setTimeout(() => setError(null), 3000);
                } else {
                    // Error setting up request
                    console.error('Toxicity check setup error:', toxicityError.message);
                    // Allow message through
                    console.warn('Toxicity check setup failed, allowing message through');
                }
                // Continue to send message even if toxicity check failed
            }

            // Message passed toxicity check, proceed with sending to backend
            console.log('Toxicity check passed, proceeding to send message to backend');
            // Message will be encrypted by the backend
            const messagePayload = {
                chat: { id: chat.id, name: chat.name },
                sender: { 
                    id: currentUser.id,
                    username: currentUser.username 
                },
                messageText: trimmedMessage,
                timestamp: new Date().toISOString()
            };

            // Check if WebSocket is connected and active
            if (!wsClient.current) {
                console.error('WebSocket client not initialized');
                throw new Error('WebSocket is not initialized. Please refresh the page.');
            }

            // Check connection state - use both connected property and state
            const isClientConnected = wsClient.current.connected === true;
            const isStateConnected = wsConnected === true;
            const isConnected = isClientConnected || isStateConnected;
            
            console.log('WebSocket connection check:', {
                clientConnected: isClientConnected,
                stateConnected: isStateConnected,
                active: wsClient.current.active,
                overall: isConnected
            });
            
            if (!isConnected) {
                console.log('WebSocket not connected, attempting to reconnect...');
                try {
                    // Try to activate/reconnect
                    if (!wsClient.current.active) {
                        console.log('Activating WebSocket client...');
                        wsClient.current.activate();
                    }
                    // Wait a moment for connection
                    await new Promise(resolve => setTimeout(resolve, 1000));
                    
                    // Check again after wait
                    const stillNotConnected = !wsClient.current.connected && !wsConnected;
                    if (stillNotConnected) {
                        console.error('Reconnection failed - still not connected');
                        throw new Error('Unable to reconnect. Please refresh the page.');
                    }
                    console.log('Reconnection successful');
                } catch (reconnectError) {
                    console.error('Reconnection failed:', reconnectError);
                    throw new Error('WebSocket connection lost. Please refresh the page to reconnect.');
                }
            }

            try {
                // Verify client is still valid before publishing
                if (!wsClient.current) {
                    throw new Error('WebSocket client is null');
                }
                
                // Double-check connection before publishing
                if (!wsClient.current.connected && !wsConnected) {
                    console.warn('Connection state mismatch - client says not connected');
                    // Try one more time to activate
                    if (!wsClient.current.active) {
                        wsClient.current.activate();
                        await new Promise(resolve => setTimeout(resolve, 500));
                    }
                    
                    if (!wsClient.current.connected) {
                        throw new Error('WebSocket connection is not active');
                    }
                }

                console.log('Publishing message to:', '/app/chat.sendMessage');
                console.log('Message payload:', messagePayload);
                
                wsClient.current.publish({
                    destination: '/app/chat.sendMessage',
                    body: JSON.stringify(messagePayload)
                });
                
                console.log('Message published successfully');
                setForm({ messageText: '' });
            } catch (publishError) {
                console.error('Error publishing message:', publishError);
                console.error('Error details:', {
                    message: publishError.message,
                    stack: publishError.stack,
                    clientExists: !!wsClient.current,
                    clientConnected: wsClient.current?.connected,
                    stateConnected: wsConnected
                });
                
                setWsConnected(false);
                throw new Error(`Failed to send message: ${publishError.message}. Please refresh the page.`);
            }
        } catch (error) {
            console.error('Error sending message:', error);
            let errorMessage = 'Failed to send message. Please try again.';
            
            if (error.response?.data?.error) {
                errorMessage = error.response.data.error;
            } else if (error.message) {
                errorMessage = error.message;
            }
            
            setModal({
                title: "Error",
                content: errorMessage,
                show: true
            });
        }
    };

    if (!chat || !currentUser) {
        return null;
    }

    return (
        <div className="messages-container">
            <div className="messages-header">
                <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flex: 1 }}>
                    <h2>{getChatDisplayName()}</h2>
                    <div 
                        style={{
                            width: '8px',
                            height: '8px',
                            borderRadius: '50%',
                            backgroundColor: wsConnected ? '#25D366' : '#f44336',
                            boxShadow: wsConnected ? '0 0 4px #25D366' : 'none'
                        }}
                        title={wsConnected ? 'Connected' : 'Disconnected'}
                    />
                </div>
                {error && <div className="error-message">{error}</div>}
            </div>
            <div className="messages-list">
                {messages.map((message, index) => (
                    <div
                        key={message.id || `${message.timestamp}-${index}`}
                        className={`message ${
                            message.sender.username === currentUser.username
                                ? 'sent'
                                : 'received'
                        }`}
                    >
                        <div className="message-content">
                            <div className="message-sender">
                                {(chat.isGroup || message.sender.username !== currentUser.username) && (
                                    <span className="sender-name">{message.sender.username}</span>
                                )}
                            </div>
                            {message.mediaUrl && (
                                <div className="message-media">
                                    {message.mediaType === 'image' ? (
                                        <img 
                                            src={`http://localhost:8080${message.mediaUrl}`} 
                                            alt="Shared image"
                                            className="media-image"
                                            onClick={() => window.open(`http://localhost:8080${message.mediaUrl}`, '_blank')}
                                        />
                                    ) : message.mediaType === 'video' ? (
                                        <video 
                                            src={`http://localhost:8080${message.mediaUrl}`}
                                            controls
                                            className="media-video"
                                        />
                                    ) : null}
                                </div>
                            )}
                            {message.messageText && (
                                <div className="message-text">{message.messageText}</div>
                            )}
                            <div className="message-time">
                                {formatMessageTime(message.timestamp)}
                            </div>
                            {message.sender.username === currentUser.username && (
                                <div className="message-actions">
                                    <button 
                                        className="edit-button"
                                        onClick={() => handleEditMessage(message)}
                                        title="Edit message"
                                    >
                                        ✏️
                                    </button>
                                    <button 
                                        className="delete-button"
                                        onClick={() => handleDeleteMessage(message.id)}
                                        title="Delete message"
                                    >
                                        🗑️
                                    </button>
                                </div>
                            )}
                        </div>
                    </div>
                ))}
                <div ref={messageEndRef} />
            </div>
            <form onSubmit={handleSubmitMessage} className="message-form">
                <input
                    type="file"
                    ref={fileInputRef}
                    onChange={handleFileUpload}
                    accept="image/*,video/*"
                    style={{ display: 'none' }}
                    id="file-upload"
                />
                <label htmlFor="file-upload" className="file-upload-button" title="Upload image or video">
                    📎
                </label>
                <input
                    type="text"
                    value={form.messageText}
                    onChange={(e) => setForm({ messageText: e.target.value })}
                    placeholder={editingMessage ? "Edit message..." : "Type a message..."}
                    className="message-input"
                />
                <button type="submit" className="send-button" disabled={uploading}>
                    {uploading ? '⏳' : editingMessage ? '✓' : '➤'}
                </button>
                {editingMessage && (
                    <button 
                        type="button" 
                        className="cancel-button"
                        onClick={() => {
                            setEditingMessage(null);
                            setForm({ messageText: '' });
                        }}
                        title="Cancel editing"
                    >
                        ✕
                    </button>
                )}
            </form>
            <Modal
                show={modal.show}
                onClose={() => setModal({ ...modal, show: false })}
                title={modal.title}
                content={modal.content}
            />
        </div>
    );
};

export default Messages;
