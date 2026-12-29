package dev.duskbot.api;

/** A square on the map. */
public final class Tile
{
	public final int x;
	public final int y;
	public final int plane;

	public Tile(int x, int y, int plane)
	{
		this.x = x;
		this.y = y;
		this.plane = plane;
	}

	/** Steps between two tiles, diagonals included. Different floors are out of reach. */
	public int distance(Tile other)
	{
		return plane != other.plane ? Integer.MAX_VALUE : Math.max(Math.abs(x - other.x), Math.abs(y - other.y));
	}

	@Override
	public boolean equals(Object o)
	{
		return o instanceof Tile && ((Tile) o).x == x && ((Tile) o).y == y && ((Tile) o).plane == plane;
	}

	@Override
	public int hashCode()
	{
		return (x * 31 + y) * 31 + plane;
	}

	@Override
	public String toString()
	{
		return x + "," + y + "," + plane;
	}
}
