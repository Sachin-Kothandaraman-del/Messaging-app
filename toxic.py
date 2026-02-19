from flask import Flask, request, jsonify
from flask_cors import CORS
import torch
from transformers import DistilBertForSequenceClassification, DistilBertTokenizer
from lime.lime_text import LimeTextExplainer


app = Flask(__name__)
# Enable CORS for all routes and origins
CORS(app, resources={
    r"/predict": {
        "origins": "*",
        "methods": ["POST", "OPTIONS"],
        "allow_headers": ["Content-Type", "Accept"]
    }
})

device = torch.device("cuda" if torch.cuda.is_available() else "cpu")

model_name = 'distilbert-base-uncased'
try:
    tokenizer = DistilBertTokenizer.from_pretrained(model_name)
    model = DistilBertForSequenceClassification.from_pretrained(model_name)
    model.load_state_dict(torch.load(r'C:\Users\Sachin_K\OneDrive\Desktop\Chat-Message-WhatsappStyle\distilbert_toxicity_model.pth', map_location=device, weights_only=False))
    model.eval()
    print("Model and tokenizer loaded successfully!")
except Exception as e:
    print(f"Error loading model or tokenizer: {e}")
    raise

explainer = LimeTextExplainer(class_names=["Non-Toxic", "Toxic"])

def predict_proba(texts):
    inputs = tokenizer(texts, return_tensors="pt", truncation=True, padding=True, max_length=512).to(device)
    with torch.no_grad():
        outputs = model(**inputs)
    probs = torch.nn.functional.softmax(outputs.logits, dim=-1).cpu().numpy()
    return probs

def predict_toxicity(text):
    
    prob = predict_proba([text])[0][1]  
    response = {"label": "Non-toxic comment", "probability": f"{prob:.2f}"}

    if prob > 0.5:
        response["label"] = "Toxic comment detected!"
        exp = explainer.explain_instance(text, predict_proba, num_features=5)
        response["explanation"] = exp.as_list()

    return response

@app.route('/predict', methods=['POST', 'OPTIONS'])
def predict():
    # Handle CORS preflight
    if request.method == 'OPTIONS':
        response = jsonify({})
        response.headers.add('Access-Control-Allow-Origin', '*')
        response.headers.add('Access-Control-Allow-Headers', 'Content-Type')
        response.headers.add('Access-Control-Allow-Methods', 'POST, OPTIONS')
        return response
    
    print("=" * 50)
    print(f"Received POST request from: {request.remote_addr}")
    print(f"Request method: {request.method}")
    print(f"Request headers: {dict(request.headers)}")
    print(f"Request content type: {request.content_type}")
    print(f"Request data (raw): {request.data}")
    
    # Try to parse JSON, with fallback
    try:
        data = request.get_json(force=True)  # force=True to parse even if Content-Type is wrong
    except Exception as e:
        print(f"Error parsing JSON: {e}")
        data = None
    
    print(f"Request data (parsed): {data}")
    print("=" * 50)
    
    if not data or 'text' not in data:
        print("Error: Invalid input - missing 'text' field")
        return jsonify({"error": "Invalid input. Please provide 'text' in JSON format."}), 400

    text = data['text']
    print(f"Checking toxicity for text: {text}")
    
    try:
        prediction = predict_toxicity(text)
        print(f"Prediction result: {prediction}")
        
        response = jsonify(prediction)
        response.headers.add('Access-Control-Allow-Origin', '*')
        response.headers.add('Access-Control-Allow-Headers', 'Content-Type')
        return response
    except Exception as e:
        print(f"Error during prediction: {str(e)}")
        import traceback
        traceback.print_exc()
        error_response = jsonify({"error": f"Error during prediction: {str(e)}"})
        error_response.headers.add('Access-Control-Allow-Origin', '*')
        return error_response, 500

@app.route('/')
@app.route('/health')
def health():
    """Verify server is reachable (e.g. open http://127.0.0.1:5001/ in browser)."""
    return jsonify({"status": "ok", "service": "toxicity", "message": "Server is running"}), 200


if __name__ == '__main__':
    print("Starting toxicity server on http://127.0.0.1:5001")
    print("Test in browser: http://127.0.0.1:5001/health")
    app.run(debug=True, host='0.0.0.0', port=5001)
