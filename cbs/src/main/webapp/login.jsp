<%@ page contentType="text/html;charset=UTF-8" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>CBS Banking - Sign In</title>
    <style>
        body {
            margin: 0;
            padding: 0;
            font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
            background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
            min-height: 100vh;
            display: flex;
            justify-content: center;
            align-items: center;
        }
        
        .signin-container {
            background: white;
            padding: 40px;
            border-radius: 12px;
            box-shadow: 0 15px 35px rgba(0,0,0,0.3);
            width: 420px;
            max-width: 90%;
        }
        
        .signin-header {
            text-align: center;
            margin-bottom: 35px;
        }
        
        .signin-header h1 {
            color: #333;
            font-size: 32px;
            margin: 0 0 10px 0;
            font-weight: 600;
        }
        
        .signin-header p {
            color: #666;
            font-size: 15px;
            margin: 0;
        }
        
        .redirect-message {
            text-align: center;
            color: #666;
            font-size: 16px;
            margin-top: 20px;
        }
        
        .spinner {
            border: 3px solid #f3f3f3;
            border-top: 3px solid #667eea;
            border-radius: 50%;
            width: 40px;
            height: 40px;
            animation: spin 1s linear infinite;
            margin: 20px auto;
        }
        
        @keyframes spin {
            0% { transform: rotate(0deg); }
            100% { transform: rotate(360deg); }
        }
    </style>
</head>
<body>
    <div class="signin-container">
        <div class="signin-header">
            <h1>CBS Banking</h1>
            <p>Core Banking System</p>
        </div>
        
        <div class="spinner"></div>
        <div class="redirect-message">
            Redirecting to sign in page...
        </div>
    </div>
    
    <script>
        // Redirect to SignIn module after 1 second
        setTimeout(function() {
            window.location.href = '<%=request.getContextPath()%>/m/User';
        }, 1000);
    </script>
</body>
</html>