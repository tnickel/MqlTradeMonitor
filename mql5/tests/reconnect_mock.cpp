// Deterministic terminal shim for the reconnect logic. One OnTimer call = one second.
// The quote clock (TimeCurrent) only advances while the market is open, as in MetaTrader.
#include <cstdint>
#include <iostream>
#include <string>
#include <vector>

using std::string;
using uint = uint32_t;
using color = int;
using datetime = int64_t;

enum { clrRed, clrLime, clrGreen, clrOrange, clrWhite };
enum { TERMINAL_CONNECTED, TERMINAL_TRADE_ALLOWED, ACCOUNT_LOGIN, ACCOUNT_EQUITY, ACCOUNT_BALANCE };
enum { TIME_DATE = 1, TIME_SECONDS = 2, WHOLE_ARRAY = -1, CP_UTF8 = 65001 };

static uint32_t tickMs = 5000;
static datetime quoteTime = 1798782360;
static bool marketOpen = false;
static int httpStatus = 200;    // -1 = server unreachable
static bool initFails = false;
static int64_t second = 0;
static std::vector<int64_t> registerAttempts, initAttempts, tradePosts;

uint GetTickCount() { return tickMs; }
datetime TimeCurrent() { return quoteTime; }
int TerminalInfoInteger(int) { return 1; }
bool IsConnected() { return true; }
bool IsTradeAllowed() { return true; }
int64_t AccountInfoInteger(int) { return 4711; }
double AccountInfoDouble(int) { return 1000; }
int GetLastError() { return httpStatus == -1 ? 5203 : 0; }
void ResetLastError() {}
string IntegerToString(int64_t v) { return std::to_string(v); }
string DoubleToString(double v, int) { return std::to_string(v); }
string TimeToString(datetime v, int = 0) { return std::to_string(v); }
int StringLen(const string &s) { return (int)s.size(); }
void GlobalVariableSet(const string &, double) {}
template <class... A> void Print(A...) {}
void UpdateStatusLabel(const string &, color) {}
int ArraySize(const std::vector<char> &a) { return (int)a.size(); }
void ArrayResize(std::vector<char> &a, int n) { a.resize(n); }
void StringToCharArray(const string &s, std::vector<char> &a, int, int, int) { a.assign(s.begin(), s.end()); a.push_back(0); }
string CharArrayToString(const std::vector<char> &a, int, int, int) { return string(a.begin(), a.end()); }
int WebRequest(const string &, const string &url, const string &, int, std::vector<char> &, std::vector<char> &, string &) {
   if (url.find("/api/trades") != string::npos) tradePosts.push_back(second);
   return httpStatus;
}

string BuildOpenTradesJson() { return "[]"; }
void SendHistoryUpdate() {}
void SendHeartbeat() {}
void SendEaLogs() {}
bool SendHttpPostWithTimeout(string url, string json, int timeout);
bool SendHttpPost(string url, string json) { return SendHttpPostWithTimeout(url, json, 5000); }
bool RegisterWithServer() { registerAttempts.push_back(second); return httpStatus == 200; }
bool SendInitialTradeList() { initAttempts.push_back(second); return httpStatus == 200 && !initFails; }

static string cfg_ServerURL = "https://example.test", cfg_UserKey = "key";
static int cfg_UpdateIntervalSeconds = 15, cfg_HeartbeatIntervalSeconds = 30, cfg_ReconnectIntervalSeconds = 30;
static int cfg_MaxReconnectAttempts = 10, cfg_LogUploadIntervalSeconds = 300, cfg_DebugMode = 0;

// PRODUCTION_CODE

static void run(int64_t seconds) {
   for (int64_t i = 0; i < seconds; i++) {
      second++; tickMs += 1000; if (marketOpen) quoteTime++;
      OnTimer();
   }
}
static void list(const char *name, const std::vector<int64_t> &v) {
   std::cout << "\"" << name << "\":[";
   for (size_t i = 0; i < v.size(); i++) std::cout << (i ? "," : "") << v[i];
   std::cout << "],";
}

int main(int argc, char **argv) {
   const string scenario = argc > 1 ? argv[1] : "";
   const int64_t HOUR = 3600;
   isRegistered = true; g_tradeListSent = true;
   if (scenario == "wrap") tickMs = 0xFFFFFFFFu - 95000u;
   if (scenario == "open") marketOpen = true;
   run(60);
   int64_t restored = 0;
   if (scenario == "restart" || scenario == "open" || scenario == "wrap") {
      httpStatus = 502; run(90); restored = second; httpStatus = 200; run(8 * HOUR);
   } else if (scenario == "long-outage") {
      httpStatus = -1; run(10 * HOUR); restored = second; httpStatus = 200; run(2 * HOUR);
   } else if (scenario == "auth") {
      httpStatus = 401; run(5 * HOUR); restored = second; httpStatus = 200; run(2 * HOUR);
   } else if (scenario == "init") {
      g_tradeListSent = false; initFails = true; run(5 * HOUR); restored = second; initFails = false; run(2 * HOUR);
   } else return 2;
   std::cout << "{";
   list("registers", registerAttempts); list("inits", initAttempts);
   int64_t firstPost = -1;
   for (int64_t t : tradePosts) if (t > restored) { firstPost = t; break; }
   const bool online = isRegistered && g_tradeListSent && !g_authFailed && !tradePosts.empty() && second - tradePosts.back() <= 15;
   std::cout << "\"restored\":" << restored << ",\"recoveredAfter\":" << (firstPost < 0 ? -1 : firstPost - restored)
             << ",\"online\":" << (online ? "true" : "false") << "}\n";
}
