import { useEffect, useState } from 'react'
import './App.css'
function getUserIdFromToken(token) {
  const payload = JSON.parse(atob(token.split(".")[1]))
  return payload.userId
}

function App() {
  const [showReservation, setShowReservation] = useState(false)
  const [selectedChargingPoint, setSelectedChargingPoint] = useState("1")
  const [showLogin, setShowLogin] = useState(false)
  const [showRegister, setShowRegister] = useState(false)
  const [reservations, setReservations] = useState([])
  const [isLoggedIn, setIsLoggedIn] = useState(false)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [registerEmail, setRegisterEmail] = useState('')
  const [registerPassword, setRegisterPassword] = useState('')
  const [toast, setToast] = useState('')
  const [showAllStations, setShowAllStations] = useState(false)

  useEffect(() => {
    const token = localStorage.getItem("token")

    if (!token) { setReservations([]); return }

    const userId = getUserIdFromToken(token)

    fetch(`http://localhost:8080/api/reservations/user`, {
      headers: {
        Authorization: `Bearer ${token}`
      }
    })
      .then(response => response.json())
      .then(data => setReservations(data))
      .catch(error => console.error(error))
  }, [isLoggedIn]);
  const createReservation = async (event) => {
    event.preventDefault()

    const formData = new FormData(event.target)

    const reservation = {
      chargingPointId: Number(formData.get('chargingPointId')),
      startTime: formData.get('startTime'),
      endTime: formData.get('endTime')
    }

    try {
      const response = await fetch('http://localhost:8080/api/reservations', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${localStorage.getItem("token")}`        },
        body: JSON.stringify(reservation)
      })

      if (!response.ok) {
        throw new Error('Reservation failed: HTTP ' + response.status)
      }

      const data = await response.json()

      setToast("Reservation created successfully!")
      setTimeout(() => setToast(""), 4000)
      setReservations(current => [...current, data]); setShowReservation(false)
    } catch (error) {
      console.error(error)
      setToast("Reservation could not be created.")
      setTimeout(() => setToast(""), 4000)
    }
  }

  const cancelReservation = async (id) => {
    try {
      const response = await fetch("http://localhost:8080/api/reservations/" + id + "/cancel", {
        method: "PUT",
        headers: {
          Authorization: `Bearer ${localStorage.getItem("token")}`
        }
      })
      if (!response.ok) {
        throw new Error("Cancel failed")
      }

      setReservations((current) =>
        current.map((reservation) =>
          reservation.id === id
            ? { ...reservation, status: "CANCELLED" }
            : reservation
        )
      )
    } catch (error) {
      console.error(error)
      setToast("Reservation could not be cancelled.")
      setTimeout(() => setToast(""), 4000)
    }
  }

  const register = async (event) => {
    event.preventDefault()

    try {
      const response = await fetch("http://localhost:8080/api/auth/register", {
        method: "POST",
        headers: {
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          email: registerEmail,
          password: registerPassword
        })
      })

      if (!response.ok) {
        throw new Error("Registration failed")
      }

      setRegisterEmail("")
      setRegisterPassword("")
      setShowRegister(false)
      setShowLogin(true)
      setToast("Account created successfully! You can now sign in.")
      setTimeout(() => setToast(""), 4000)
    } catch (error) {
      console.error(error)
      setToast("Account could not be created.")
      setTimeout(() => setToast(""), 4000)
    }
  }

  const openReservation = (chargingPointId) => {
    if (!isLoggedIn) {
      setToast("Please sign in to make a reservation.")
      setTimeout(() => setToast(""), 4000)
      return
    }

    setSelectedChargingPoint(chargingPointId)
    setShowReservation(true)
  }

  const logout = () => {
    localStorage.removeItem("token")
    setIsLoggedIn(false)
    setReservations([])
    setToast("Signed out successfully!")
    setTimeout(() => setToast(""), 4000)
  }

  const login = async (event) => {
    event.preventDefault()

    try {
      const response = await fetch("http://localhost:8080/api/auth/login", {
        method: "POST",
        headers: {
          "Content-Type": "application/json"
        },        body: JSON.stringify({ email, password })
      })

      if (!response.ok) {
        throw new Error("Login failed")
      }

      const token = (await response.text()).trim()
      localStorage.setItem("token", token)
      setIsLoggedIn(true)
      setEmail("")
      setPassword("")
      setShowLogin(false)
      setToast("Signed in successfully!")
      setTimeout(() => setToast(""), 4000)
    } catch (error) {
      console.error(error)
      setToast("Invalid email or password.")
      setTimeout(() => setToast(""), 4000)
    }
  }
  return (
    <div className="app">
      {toast && (
        <div className="toast">
          <span>✓</span>
          {toast}
        </div>
      )}
      <header className="navbar">
        <div className="logo">
          <span>⚡</span> SmartCharge
        </div>

        <nav>
          <a href="#stations">Charging Stations</a>
          <a href="#reservations">My Reservations</a>
          <a href="#history">History</a>
        </nav>

        <div>
          {isLoggedIn ? (
            <button className="login-btn" onClick={logout}>Sign Out</button>
          ) : (
            <>
              <button className="login-btn" onClick={() => setShowLogin(true)}>Sign In</button>
              <button className="login-btn" onClick={() => setShowRegister(true)}>Create Account</button>
            </>
          )}
        </div>
      </header>

      <main>
        <section className="hero-section">
          <div className="hero-content">
            <p className="eyebrow">SMART EV CHARGING NETWORK</p>

            <h1>
              Charge your car.
              <br />
              <span>Simple. Fast. Smart.</span>
            </h1>

            <p className="hero-text">
              Find available charging stations, reserve your charging point
              and manage your EV charging sessions easily.
            </p>

            <button
              className="primary-btn"
              onClick={() => openReservation("1")}
            >
              Reserve a Charging Point <span>→</span>
            </button>
          </div>
        </section>

        <section id="stations" className="stations-section">
          <div className="section-title">
            <div>
              <p className="eyebrow">AVAILABLE NOW</p>
              <h2>Charging Stations</h2>
            </div>
            <button className="secondary-btn" onClick={() => setShowAllStations(!showAllStations)}>{showAllStations ? "Show Less" : "View All"}</button>
          </div>

          <div className="station-grid">
            <div className="station-card">
              <div className="station-top">
                <h3>Yeditepe University</h3>
                <span className="available">Available</span>
              </div>
              <p>📍 Istanbul, Ataşehir</p>
              <div className="station-info">
                <span>⚡ 22 kW</span>
                <span>🔌 Type 2</span>
                <span>₺8 / kWh</span>
              </div>
              <button className="reserve-btn" onClick={() => openReservation("1")}>
                Reserve
              </button>
            </div>

            <div className="station-card">
              <div className="station-top">
                <h3>Ataşehir Station</h3>
                <span className="available">Available</span>
              </div>
              <p>📍 Istanbul, Ataşehir</p>
              <div className="station-info">
                <span>⚡ 11 kW</span>
                <span>🔌 Type 2</span>
                <span>₺7 / kWh</span>
              </div>
              <button className="reserve-btn" onClick={() => openReservation("2")}>
                Reserve
              </button>
            </div>

            <div className="station-card unavailable-card">
              <div className="station-top">
                <h3>Kadıköy Station</h3>
                <span className="busy">Busy</span>
              </div>
              <p>📍 Istanbul, Kadıköy</p>
              <div className="station-info">
                <span>⚡ 22 kW</span>
                <span>🔌 Type 2</span>
                <span>₺9 / kWh</span>
              </div>
              <button className="disabled-btn">Currently Busy</button>
            </div>

            {showAllStations && (
              <>
                <div className="station-card">
                  <div className="station-top">
                    <h3>Halkalı / Atakent</h3>
                    <span className="available">Available</span>
                  </div>
                  <p>📍 Istanbul, Halkalı / Atakent</p>
                  <div className="station-info">
                    <span>⚡ 22 kW</span>
                    <span>🔌 Type 2</span>
                    <span>₺8 / kWh</span>
                  </div>
                  <button className="reserve-btn" onClick={() => openReservation("15")}>
                    Reserve
                  </button>
                </div>

                <div className="station-card">
                  <div className="station-top">
                    <h3>Kartal Station</h3>
                    <span className="available">Available</span>
                  </div>
                  <p>📍 Istanbul, Kartal</p>
                  <div className="station-info">
                    <span>⚡ 11 kW</span>
                    <span>🔌 Type 2</span>
                    <span>₺7 / kWh</span>
                  </div>
                  <button className="reserve-btn" onClick={() => openReservation("16")}>
                    Reserve
                  </button>
                </div>

                <div className="station-card">
                  <div className="station-top">
                    <h3>Sirkeci Station</h3>
                    <span className="available">Available</span>
                  </div>
                  <p>📍 Istanbul, Sirkeci</p>
                  <div className="station-info">
                    <span>⚡ 22 kW</span>
                    <span>🔌 Type 2</span>
                    <span>₺9 / kWh</span>
                  </div>
                  <button className="reserve-btn" onClick={() => openReservation("17")}>
                    Reserve
                  </button>
                </div>
              </>
            )}
          </div>
        </section>

        {isLoggedIn && (
        <section id="history" className="reservation-section">
          <div>
            <p className="eyebrow">PAST ACTIVITY</p>
            <h2>History</h2>
            <div className="reservation-list">
              {reservations.filter(r => r.status === "CANCELLED" || r.status === "COMPLETED").length === 0 ? <p>No reservation history yet.</p> : reservations.filter(r => r.status === "CANCELLED" || r.status === "COMPLETED").map((reservation) => (
                <div className="reservation-card" key={reservation.id}>
                  <div>
                    <h3>Reservation #{reservation.id}</h3>
                    <p>Charging Point {reservation.chargingPointId}</p>
                    <p>{reservation.startTime} - {reservation.endTime}</p>
                  </div>
                  <div><span className="busy">{reservation.status}</span></div>
                </div>
              ))}
            </div>
          </div>
        </section>
        )}

        {isLoggedIn && (
        <section id="reservations" className="reservation-section">
          <div>
            <p className="eyebrow">YOUR ACTIVITY</p>
            <h2>My Reservations</h2>
            <div className="reservation-list">{reservations.length === 0 ? <p>No reservations yet.</p> : reservations.map((reservation) => (<div className="reservation-card" key={reservation.id}><div><h3>Reservation #{reservation.id}</h3><p>Charging Point {reservation.chargingPointId}</p><p>{reservation.startTime} - {reservation.endTime}</p></div><div><span className={reservation.status === "ACTIVE" ? "available" : "busy"}>{reservation.status}</span>{reservation.status === "ACTIVE" && <button className="reserve-btn" onClick={() => cancelReservation(reservation.id)}>Cancel</button>}</div></div>))}</div>          </div>
          <button
            className="primary-btn"
            onClick={() => setShowReservation(true)}
          >
            Make a Reservation
          </button>
        </section>
        )}
      </main>

      {showLogin && (
        <div className="modal-overlay">
          <form className="modal" onSubmit={login}>
            <button
              type="button"
              className="close-btn"
              onClick={() => setShowLogin(false)}
            >
              ×
            </button>

            <p className="eyebrow">WELCOME BACK</p>
            <h2>Login to SmartCharge</h2>

            <label>Email</label>
            <input
              type="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              required
            />

            <label>Password</label>
            <input
              type="password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
            />

            <button className="primary-btn full-btn" type="submit">
              Login
            </button>
          </form>
        </div>
      )}
      {showRegister && (
        <div className="modal-overlay">
          <form className="modal" onSubmit={register}>
            <button
              type="button"
              className="close-btn"
              onClick={() => setShowRegister(false)}
            >
              ×
            </button>

            <p className="eyebrow">JOIN SMARTCHARGE</p>
            <h2>Create Account</h2>

            <label>Email</label>
            <input
              type="email"
              value={registerEmail}
              onChange={(event) => setRegisterEmail(event.target.value)}
              required
            />

            <label>Password</label>
            <input
              type="password"
              value={registerPassword}
              onChange={(event) => setRegisterPassword(event.target.value)}
              required
            />

            <button className="primary-btn full-btn" type="submit">
              Create Account
            </button>
          </form>
        </div>
      )}

      {showReservation && (
        <div className="modal-overlay">
          <form className="modal" onSubmit={createReservation}>
            <button
              className="close-btn"
              onClick={() => setShowReservation(false)}
            >
              ×
            </button>

            <p className="eyebrow">NEW RESERVATION</p>
            <h2>Reserve a Charging Point</h2>

            <label>Charging Station</label>
            <select name="chargingPointId" value={selectedChargingPoint} onChange={(event) => setSelectedChargingPoint(event.target.value)}>
              <option value="1">Yeditepe University</option>
              <option value="2">Ataşehir Station</option>
              <option value="15">Halkalı / Atakent</option>
              <option value="16">Kartal Station</option>
              <option value="17">Sirkeci Station</option>
            </select>

            <label>Start Time</label>
            <input name="startTime" type="datetime-local" required />

            <label>End Time</label>
            <input name="endTime" type="datetime-local" required />

            <button
              className="primary-btn full-btn"
              type="submit"
            >
              Confirm Reservation
            </button>
          </form>
        </div>
      )}
    </div>
  )
}

export default App
